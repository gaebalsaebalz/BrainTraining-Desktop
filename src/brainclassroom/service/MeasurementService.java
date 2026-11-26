package brainclassroom.service;

import brainclassroom.model.Difficulty;
import brainclassroom.model.GameMode;
import brainclassroom.model.GameType;
import brainclassroom.model.MeasurementConfig;
import brainclassroom.model.MeasurementSubmission;
import brainclassroom.model.MeasurementView;
import brainclassroom.model.RotationAnswer;
import brainclassroom.model.RotationJudgement;
import brainclassroom.model.RotationProblem;
import brainclassroom.model.SessionStatus;
import brainclassroom.model.SessionStatus.Storage.AnswerOutcome;
import brainclassroom.model.SessionStatus.Storage.FileRepository;
import brainclassroom.model.SessionStatus.Storage.MeasurementAnswer;
import brainclassroom.model.SessionStatus.Storage.MeasurementResult;
import brainclassroom.model.SessionStatus.Storage.ScoreStatus;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.LongSupplier;

/**
 * 2단계 인지 측정 공통 회차 서비스.
 *
 * GUI -> 이 서비스(회차/시간/난이도/기록) -> RotatingShapeGame(출제/판정).
 * 파일 저장은 FileRepository 담당이며 지식학습 PracticeService는 변경하지 않는다.
 *
 * 실제 RotatingShapeGame 출제·판정이 아직 미구현인 동안에는 게임 담당자의 구현
 * 또는 동일 계약을 따르는 테스트용 게임을 주입해야 한다.
 */
public final class MeasurementService {
    private static final long NANOS_PER_MILLI = 1_000_000L;
    private final RotatingShapeGame game;
    private final FileRepository repository;
    private final Clock clock;
    private final LongSupplier nanoClock;
    private final MeasurementConfig config;
    private final ConcurrentMap<String, Session> sessions = new ConcurrentHashMap<String, Session>();

    /**
     * 저장소를 아직 연결하지 않았다면 진행·판정까지 동작하고, finishMeasurement는 예외로 거부한다.
     * 저장 성공을 가장해 null이나 가짜 결과를 반환하지 않는다.
     */
    public MeasurementService(RotatingShapeGame game, FileRepository repository) {
        this(game, repository, Clock.systemUTC(), System::nanoTime,
                MeasurementConfig.proposedDefaults());
    }

    /** Clock은 저장 시각, nanoClock은 경과시간을 위한 단조 시간 공급자다. */
    public MeasurementService(RotatingShapeGame game, FileRepository repository,
            Clock clock, LongSupplier nanoClock, MeasurementConfig config) {
        this.game = Objects.requireNonNull(game, "게임 규칙");
        this.repository = repository; // 저장 담당자 구현이 연결될 때까지 null 허용
        this.clock = Objects.requireNonNull(clock, "저장용 시계");
        this.nanoClock = Objects.requireNonNull(nanoClock, "단조 시계");
        this.config = Objects.requireNonNull(config, "측정 설정");
    }

    /** 사용자가 게임을 시작한다. 초기 난이도 정책은 주입된 MeasurementConfig를 따른다. */
    public MeasurementView startMeasurement(String userId, String gameId) {
        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("사용자 ID가 필요합니다.");
        }
        GameType type = GameType.fromGameId(gameId)
                .orElseThrow(() -> new IllegalArgumentException("알 수 없는 게임 ID입니다."));
        if (type.getMode() != GameMode.MEASUREMENT || type != game.getGameType()) {
            throw new IllegalArgumentException("이 측정 서비스에서 지원하지 않는 게임 ID입니다.");
        }
        RotationProblem first = requireProblem(game.createProblem(config.getInitialDifficulty()),
                config.getInitialDifficulty());
        String sessionId = UUID.randomUUID().toString();
        long now = nanoClock.getAsLong();
        Session session = new Session(sessionId, userId.trim(), type, first, clock.instant(), now);
        sessions.put(sessionId, session);
        return session.toView(now);
    }

    /** 상태 조회는 문제를 바꾸거나 남은 시간을 초기화하지 않는다. */
    public MeasurementView getMeasurementView(String sessionId) {
        Session s = requireSession(sessionId);
        synchronized (s) {
            long now = nanoClock.getAsLong();
            s.refresh(now);
            return s.toView(now);
        }
    }

    /** 화면 타이머 이벤트도 서버 기준 경과를 확인할 뿐 종료를 강제하지 않는다. */
    public MeasurementView handleMeasurementTimeout(String sessionId) {
        return getMeasurementView(sessionId);
    }

    /**
     * 시간·문제 ID·중복 입력을 먼저 검증한 다음 게임 규칙으로 판정한다.
     * 정답 보너스·연속 정오답·다음 출제는 공통 서비스가 한 번만 반영한다.
     * 현재는 제출 시점부터 다음 문제 응답 시간을 잰다. GUI의 피드백 표시 시간도
     * 다음 문제 응답 시간과 회차 제한 시간에 포함된다. 제외 여부는 팀 합의 전이다.
     */
    public MeasurementSubmission submitMeasurementInput(String sessionId, RotationAnswer answer) {
        if (answer == null) {
            throw new IllegalArgumentException("제출 답안이 필요합니다.");
        }
        Session s = requireSession(sessionId);
        synchronized (s) {
            long now = nanoClock.getAsLong();
            s.refresh(now); // 만료 뒤에는 judge를 절대로 호출하지 않는다
            if (s.status != SessionStatus.IN_PROGRESS) {
                throw new IllegalStateException("종료된 회차에는 답안을 제출할 수 없습니다.");
            }
            String id = answer.getProblemId();
            if (!s.current.getProblemId().equals(id)) {
                if (s.answeredIds.contains(id)) {
                    throw new IllegalStateException("이미 처리된 문제의 중복 제출입니다.");
                }
                throw new IllegalArgumentException("현재 문제와 제출 문제 ID가 다릅니다.");
            }

            RotationJudgement judgement = Objects.requireNonNull(
                    game.judge(s.current, answer), "게임 판정 결과");
            boolean correct = judgement.isCorrect();
            int nextCorrectStreak = correct ? s.correctStreak + 1 : 0;
            int nextIncorrectStreak = correct ? 0 : s.incorrectStreak + 1;
            Difficulty nextDifficulty = s.difficulty;
            if (nextCorrectStreak == 2) {
                nextDifficulty = moveDifficulty(s.difficulty, 1);
                nextCorrectStreak = 0;
            } else if (nextIncorrectStreak == 2) {
                nextDifficulty = moveDifficulty(s.difficulty, -1);
                nextIncorrectStreak = 0;
            }

            boolean lastQuestion = s.answers.size() + 1 >= config.getMaxProblems();
            RotationProblem next = null;
            if (!lastQuestion) {
                // 출제 실패/문제 ID 충돌이면 답안 기록과 보너스는 아직 바뀌지 않는다.
                next = requireProblem(game.createProblem(nextDifficulty), nextDifficulty);
                if (s.presentedIds.contains(next.getProblemId())) {
                    throw new IllegalStateException("같은 측정 회차에서 문제 ID가 중복되었습니다.");
                }
            }

            long responseMillis = Math.max(0L, now - s.problemStartedNanos) / NANOS_PER_MILLI;
            MeasurementAnswer record = new MeasurementAnswer(
                    s.sessionId, id, s.gameType.getGameId(), s.gameType.getArea(),
                    s.difficulty, Integer.toString(answer.getSelectedOptionNumber()),
                    correct ? AnswerOutcome.CORRECT : AnswerOutcome.INCORRECT,
                    Long.valueOf(responseMillis),
                    judgement.isMirrorError() ? "MIRROR_ERROR" : null,
                    config.getPolicyVersion());

            // 여기부터 제출 1회를 확정한다.
            s.answers.add(record);
            s.answeredIds.add(id);
            if (correct) {
                s.correctCount++;
                long cap = toNanos(config.getRemainingCapMillis());
                long room = cap - s.remainingNanos;
                s.remainingNanos += Math.min(room, toNanos(config.getBonusMillis()));
            } else {
                s.incorrectCount++;
            }
            s.correctStreak = nextCorrectStreak;
            s.incorrectStreak = nextIncorrectStreak;
            s.difficulty = nextDifficulty;
            if (nextDifficulty.compareTo(s.highestDifficulty) > 0) {
                s.highestDifficulty = nextDifficulty;
            }

            if (lastQuestion) {
                s.complete("QUESTION_LIMIT", now);
            } else {
                s.current = next;
                s.presentedIds.add(next.getProblemId());
                s.problemStartedNanos = now;
            }
            return new MeasurementSubmission(s.toView(now), judgement);
        }
    }

    /** 진행 중인 회차만 취소한다. 취소 회차는 완료 통계에 저장하지 않는다. */
    public MeasurementView cancelMeasurement(String sessionId) {
        Session s = requireSession(sessionId);
        synchronized (s) {
            long now = nanoClock.getAsLong();
            s.refresh(now);
            if (s.status != SessionStatus.IN_PROGRESS) {
                throw new IllegalStateException("진행 중인 측정만 취소할 수 있습니다.");
            }
            s.status = SessionStatus.CANCELLED;
            s.complete("CANCELLED", now);
            return s.toView(now);
        }
    }

    /**
     * 풀이가 완료된 회차에 대해 저장소 저장 성공 후 결과를 반환한다.
     * IOException 발생 시 계산된 동일 결과/ID를 보존해 재요청으로 저장을 재시도한다.
     */
    public MeasurementResult finishMeasurement(String sessionId) throws IOException {
        Session s = requireSession(sessionId);
        synchronized (s) {
            s.refresh(nanoClock.getAsLong());
            if (s.status != SessionStatus.COMPLETED) {
                throw new IllegalStateException("완료된 회차만 결과를 저장할 수 있습니다.");
            }
            if (s.result == null) {
                int unanswered = s.unansweredCount;
                Instant ended = s.endedAt.isBefore(s.startedAt) ? s.startedAt : s.endedAt;
                s.result = new MeasurementResult(s.sessionId, s.userId,
                        s.gameType.getGameId(), s.gameType.getArea(), SessionStatus.COMPLETED,
                        s.startedAt, ended, s.endReason, config.getInitialDifficulty(),
                        s.highestDifficulty, s.correctCount, s.incorrectCount, unanswered,
                        ScoreStatus.NOT_CALCULATED, null, config.getPolicyVersion(), null);
            }
            if (!s.saved) {
                if (repository == null) {
                    throw new IllegalStateException("저장소 미연결: FileRepository를 주입해야 합니다.");
                }
                repository.saveMeasurementResult(s.result, List.copyOf(s.answers));
                s.saved = true;
            }
            return s.result;
        }
    }

    private Session requireSession(String sessionId) {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new IllegalArgumentException("측정 회차 ID가 필요합니다.");
        }
        Session s = sessions.get(sessionId);
        if (s == null) {
            throw new IllegalArgumentException("존재하지 않는 측정 회차 ID입니다.");
        }
        return s;
    }

    private static RotationProblem requireProblem(RotationProblem problem, Difficulty expected) {
        if (problem == null || problem.getDifficulty() != expected) {
            throw new IllegalStateException("출제 게임의 문제 또는 난이도가 올바르지 않습니다.");
        }
        return problem;
    }

    private static Difficulty moveDifficulty(Difficulty current, int direction) {
        int next = Math.max(0, Math.min(Difficulty.values().length - 1,
                current.ordinal() + direction));
        return Difficulty.values()[next]; // 실행 중 난이도 이동용, 저장에 ordinal 사용 안 함
    }

    private static long toNanos(long millis) { return millis * NANOS_PER_MILLI; }

    private final class Session {
        private final String sessionId;
        private final String userId;
        private final GameType gameType;
        private final Instant startedAt;
        private final long startedNanos;
        private long lastCheckedNanos;
        private long problemStartedNanos;
        private long endedNanos;
        private Instant endedAt;
        private long remainingNanos = toNanos(config.getInitialMillis());
        private RotationProblem current;
        private Difficulty difficulty = config.getInitialDifficulty();
        private Difficulty highestDifficulty = config.getInitialDifficulty();
        private SessionStatus status = SessionStatus.IN_PROGRESS;
        private String endReason;
        private int correctCount;
        private int incorrectCount;
        private int unansweredCount;
        private int correctStreak;
        private int incorrectStreak;
        private final Set<String> presentedIds = new HashSet<String>();
        private final Set<String> answeredIds = new HashSet<String>();
        private final List<MeasurementAnswer> answers = new ArrayList<MeasurementAnswer>();
        private MeasurementResult result;
        private boolean saved;

        private Session(String id, String user, GameType type,
                RotationProblem first, Instant start, long now) {
            sessionId = id;
            userId = user;
            gameType = type;
            startedAt = start;
            startedNanos = now;
            lastCheckedNanos = now;
            problemStartedNanos = now;
            current = first;
            presentedIds.add(first.getProblemId());
        }

        private void refresh(long now) {
            if (status != SessionStatus.IN_PROGRESS) return;
            long delta = Math.max(0L, now - lastCheckedNanos);
            long elapsedBefore = Math.max(0L, lastCheckedNanos - startedNanos);
            long totalRemaining = Math.max(0L, toNanos(config.getTotalLimitMillis()) - elapsedBefore);
            boolean totalLimitFirst = totalRemaining <= remainingNanos;
            long untilEnd = Math.min(remainingNanos, totalRemaining);
            if (delta >= untilEnd) {
                // 조회가 늦어져 두 한도를 모두 넘었어도 실제로 먼저 도달한 종료 사유를 보존한다.
                remainingNanos -= Math.min(remainingNanos, untilEnd);
                long expiredAt = lastCheckedNanos + untilEnd;
                lastCheckedNanos = expiredAt;
                complete(totalLimitFirst ? "TOTAL_TIME_LIMIT" : "TIME_EXPIRED", expiredAt);
            } else {
                remainingNanos -= delta;
                if (now > lastCheckedNanos) lastCheckedNanos = now;
            }
        }

        private void complete(String reason, long now) {
            if (status == SessionStatus.IN_PROGRESS) {
                status = SessionStatus.COMPLETED;
            }
            endReason = reason;
            if (("TIME_EXPIRED".equals(reason) || "TOTAL_TIME_LIMIT".equals(reason))
                    && current != null) {
                // 저장소는 결과의 미응답 수와 문항별 UNANSWERED 기록이 일치해야 한다.
                // 만료 당시 제시된 문제를 제출 입력 없이 한 번만 기록한다.
                answers.add(new MeasurementAnswer(sessionId, current.getProblemId(),
                        gameType.getGameId(), gameType.getArea(), difficulty, null,
                        AnswerOutcome.UNANSWERED, null, null, config.getPolicyVersion()));
                unansweredCount++;
            }
            endedNanos = now;
            endedAt = clock.instant();
            current = null;
        }

        private MeasurementView toView(long now) {
            long stop = status == SessionStatus.IN_PROGRESS ? now : endedNanos;
            long elapsed = Math.max(0L, stop - startedNanos) / NANOS_PER_MILLI;
            elapsed = Math.min(elapsed, config.getTotalLimitMillis());
            long totalRemainingNanos = Math.max(0L, toNanos(config.getTotalLimitMillis())
                    - Math.max(0L, stop - startedNanos));
            long displayRemainingNanos = status == SessionStatus.IN_PROGRESS
                    ? Math.min(remainingNanos, totalRemainingNanos) : 0L;
            long remainingMillis = displayRemainingNanos == 0L ? 0L
                    : 1L + (displayRemainingNanos - 1L) / NANOS_PER_MILLI;
            return new MeasurementView(sessionId, gameType.getGameId(), status,
                    status == SessionStatus.IN_PROGRESS ? current.toView() : null,
                    remainingMillis, elapsed, correctCount + incorrectCount, correctCount, incorrectCount,
                    difficulty, highestDifficulty, correctStreak, incorrectStreak, endReason);
        }
    }
}
