package brainclassroom.onboarding;

import brainclassroom.model.AssessmentScoreMethod;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

public final class StarterAssessmentCheck {
    private static int checks;

    private record LogicScale(List<String> leftItems, List<String> rightItems,
            boolean leftHeavier) {
    }

    private StarterAssessmentCheck() {
    }

    public static void main(String[] args) {
        checkProfileValidation();
        checkDeterministicGeneration();
        checkCompleteAssessment();
        checkDeadlineAndDuplicateProtection();
        checkCorrectAnswerProgression();
        checkSkipArea();
        checkPresentationMode();
        checkSingleAreaStartingDifficulty();
        checkScoreFormula();
        checkFinalScoreAdjustments();
        checkMathChoiceVariety();
        checkManySeeds();
        System.out.println(checks + " service checks passed");
    }

    private static void checkProfileValidation() {
        ProfileService profiles = new ProfileService();
        reject(() -> profiles.create("   ", 8, "선택 안 함", "곰"), "공백 이름 거부");
        reject(() -> profiles.create("가".repeat(21), 8, "여자", "곰"), "이름 길이 검증");
        reject(() -> profiles.create("가", 14, "여자", "곰"), "나이 범위 검증");
        reject(() -> profiles.create("가", 8, "모름", "곰"), "알 수 없는 성별 거부");
        reject(() -> profiles.create("가", 8, "여자", "용"), "알 수 없는 아바타 거부");
        StudentProfile profile = profiles.create("  연습친구  ", 8, "선택 안 함", "토끼");
        check(profile.name().equals("연습친구") && !profile.id().isBlank(),
                "이름 정리와 서비스 ID 생성");
    }

    private static void checkDeterministicGeneration() {
        AtomicLong firstTime = new AtomicLong();
        AtomicLong secondTime = new AtomicLong();
        StarterAssessmentService first = new StarterAssessmentService(
                firstTime::get, new Random(2026));
        StarterAssessmentService second = new StarterAssessmentService(
                secondTime::get, new Random(2026));
        reject(first::previewInputs, "실제 전체 테스트는 시연 정답 대본 접근 차단");
        reject(new StarterAssessmentService().singleArea("math")::previewInputs,
                "실제 분야별 게임도 시연 정답 대본 접근 차단");
        var preview = StarterAssessmentService.forPreview("math", firstTime::get);
        var replay = StarterAssessmentService.forPreview("math", firstTime::get);
        check(preview.current().equals(replay.current()) && preview.previewInputs().equals(replay.previewInputs()),
                "예시 반복에서 첫 문제와 풀이 순서 재현");
        check(first.current().equals(second.current()), "같은 시드의 첫 문제 재현");
        List<Integer> answer = mathAnswer(first.current());
        check(first.submitPair(first.current().id(), answer)
                == StarterAssessmentService.SubmissionStatus.ACCEPTED, "첫 결정적 문제 제출");
        check(second.submitPair(second.current().id(), answer)
                == StarterAssessmentService.SubmissionStatus.ACCEPTED, "둘째 결정적 문제 제출");
        check(first.current().equals(second.current()), "같은 입력 뒤 다음 문제 재현");
    }

    private static void checkCompleteAssessment() {
        AtomicLong time = new AtomicLong();
        StarterAssessmentService service = new StarterAssessmentService(
                time::get, new Random(77));
        reject(service::result, "미완료 결과 조회 차단");

        int viewed = 0;
        for (int area = 1; area <= 6; area++) {
            for (int question = 1; question <= 7; question++) {
                StarterAssessmentService.QuestionView view = service.current();
                int expectedDifficulty = Math.min(3, (view.questionNumber() - 1) / 2 + 1);
                check(view.areaNumber() == area && view.questionNumber() == question,
                        "분야별 연속 문항 번호 " + viewed);
                check(view.difficulty() == expectedDifficulty,
                        "단계별 정답 두 개마다 난이도 상승 " + viewed);
                check(view.remainingMillis() <= 30_000 && view.remainingMillis() > 0,
                        "분야별 30초 남은 시간 " + viewed);
                verifyQuestion(view);

                StarterAssessmentService.SubmissionStatus status;
                if (view.areaId().equals("memory")) {
                    check(view.phase() == StarterAssessmentService.Phase.MEMORIZE,
                            "기억 문제 제시 단계 " + viewed);
                    reject(() -> service.submitSequence(view.id(), sequence(view.stimulus())),
                            "2초 제시 중 기억 응답 차단 " + viewed);
                    time.addAndGet(1_999_000_000L);
                    check(service.current().phase() == StarterAssessmentService.Phase.MEMORIZE,
                            "2초 이전 기억 자극 유지 " + viewed);
                    time.addAndGet(1_000_000L);
                    StarterAssessmentService.QuestionView answerView = service.current();
                    check(answerView.phase() == StarterAssessmentService.Phase.ANSWER
                            && answerView.stimulus().isEmpty(), "2초 경계에서 기억 입력 전환 " + viewed);
                    time.addAndGet(500_000_000L);
                    status = service.submitSequence(view.id(), sequence(view.stimulus()));
                } else {
                    time.addAndGet(500_000_000L);
                    status = submitCorrect(service, view);
                }
                check(status == StarterAssessmentService.SubmissionStatus.ACCEPTED,
                        "정상 제출 상태 " + viewed);
                viewed++;
            }
            StarterAssessmentService.QuestionView pending = service.current();
            check(pending.difficulty() == 3 && pending.questionNumber() == 8,
                    "여섯 문제 뒤에도 3단계 계속 출제 " + area);
            StarterAssessmentService.SubmissionStatus skipped = service.skipArea(pending.id());
            check(skipped == (area == 6 ? StarterAssessmentService.SubmissionStatus.COMPLETE
                    : StarterAssessmentService.SubmissionStatus.ACCEPTED),
                    "3단계 분야 건너뛰기 상태 " + area);
            service.confirmArea();
        }

        check(viewed == 42, "6분야에서 3단계 추가 문제까지 풀이");
        check(service.responses().size() == 42, "제출 응답 42개 보관");
        check(service.responses().stream().allMatch(response -> response.elapsedMillis() == 500),
                "기억 제시 2초를 제외한 실제 풀이시간 기록");
        AssessmentResult result = service.result();
        check(result.areas().stream().allMatch(area -> area.correctCount() == 7
                && area.attemptedCount() == 7 && area.reachedDifficulty() == 3
                && area.totalCorrectResponseMillis() == 3_500
                && area.score() == 2215), "단계별 정답 2·2·3개와 각 500ms의 점수를 제한 없이 합산");
        check(result.areas().stream().allMatch(area -> area.questionCount() == 7)
                && result.areas().stream().map(AssessmentResult.AreaResult::finalScore).toList()
                        .equals(List.of(738, 554, 184, 738, 222, 123)),
                "같은 원점수도 분야별 비율로 최종 환산");
        check(result.maximumScore() == 738 && result.relativeScore(result.areas().get(0)) == 1
                && result.relativeScore(result.areas().get(3)) == 1
                && result.relativeScore(result.areas().get(1)) < 1,
                "환산 후 동점 최고점인 수학·기억만 바깥 꼭짓점");
        check(service.result().equals(result), "결과 반복 조회 불변");
        check(service.submit("old", 0) == StarterAssessmentService.SubmissionStatus.COMPLETE,
                "완료 뒤 제출은 완료 상태 반환");
        immutable(result.areas(), "결과 목록 불변");
        immutable(service.responses(), "응답 목록 불변");
    }

    private static void verifyQuestion(StarterAssessmentService.QuestionView view) {
        immutable(view.choices(), "보기 목록 불변");
        immutable(view.sceneItems(), "장면 목록 불변");
        switch (view.areaId()) {
            case "math" -> verifyMath(view);
            case "logic" -> verifyLogic(view);
            case "spatial" -> verifySpatial(view);
            case "memory" -> verifyMemory(view);
            case "attention" -> verifyAttention(view);
            case "flexibility" -> verifyFlexibility(view);
            default -> throw new AssertionError("알 수 없는 분야");
        }
    }

    private static void verifyMath(StarterAssessmentService.QuestionView view) {
        check(view.choices().size() == 4 && view.selectionsRequired() == 2,
                "수학 보기 4개·두 묶음 선택");
        int target = third(view.target());
        int[][] ranges = {{3, 8}, {6, 11}, {12, 20}};
        check(target >= ranges[view.difficulty() - 1][0]
                && target <= ranges[view.difficulty() - 1][1], "수학 난이도별 목표 개수");
        List<Integer> counts = view.choices().stream().map(StarterAssessmentCheck::third).toList();
        check(counts.stream().allMatch(count -> count > 0 && count <= 27),
                "물체 보기는 표시 가능한 양의 개수");
        check(new HashSet<>(counts).size() == 4, "둘둘 덧샘 보기의 물체 수는 서로 다름");
        check(counts.stream().noneMatch(count -> count == target), "목표와 같은 수인 보기 제외");
        if (target >= 20) {
            check(counts.stream().allMatch(count -> count < target || count - target >= 6),
                    "목표 20 이상에서는 큰 보기가 최소 6 이상 차이");
        } else if (target >= 10) {
            check(counts.stream().allMatch(count -> count < target || count - target >= 3),
                    "목표 10~19에서는 큰 보기가 최소 3 이상 차이");
        }
        int pairs = 0;
        for (int first = 0; first < 4; first++) {
            for (int second = first + 1; second < 4; second++) {
                if (third(view.choices().get(first)) + third(view.choices().get(second)) == target) {
                    pairs++;
                }
            }
        }
        check(pairs == 1, "수학 정답 묶음 조합 하나");
        view.choices().forEach(StarterAssessmentCheck::checkThreePartSpec);
        checkThreePartSpec(view.target());
    }

    private static void verifyLogic(StarterAssessmentService.QuestionView view) {
        check(view.prompt().equals("가장 무거운 물체를 골라요"),
                "저울 추리는 모든 단계에서 가장 무거운 물체만 질문");
        check(view.choices().size() == 3 && view.selectionsRequired() == 1,
                "논리 저울 후보 3개");
        check(!view.prompt().contains("가운데") && view.sceneItems().size() == view.difficulty() + 1,
                "순서 문제 제거·난이도별 저울 수");
        List<Integer> panSizes = new ArrayList<>();
        Set<String> used = new HashSet<>();
        for (String scale : view.sceneItems()) {
            LogicScale parsed = logicScale(scale);
            Set<String> leftItems = new HashSet<>(parsed.leftItems());
            Set<String> rightItems = new HashSet<>(parsed.rightItems());
            check(leftItems.stream().noneMatch(rightItems::contains),
                    "저울 양쪽에서 같은 물체가 상쇄되지 않음");
            for (List<String> items : List.of(parsed.leftItems(), parsed.rightItems())) {
                panSizes.add(items.size());
                used.addAll(items);
            }
        }
        long doublePans = panSizes.stream().filter(size -> size == 2).count();
        long triplePans = panSizes.stream().filter(size -> size == 3).count();
        if (view.difficulty() == 1) {
            check(panSizes.size() == 4 && panSizes.stream().allMatch(size -> size == 1),
                    "논리 1단계 저울 2개·모든 접시 1개");
        } else if (view.difficulty() == 2) {
            check(panSizes.size() == 6 && doublePans == 2 && triplePans == 0,
                    "논리 2단계 여섯 접시 중 두 접시 2개");
        } else {
            check(panSizes.size() == 8 && doublePans == 3 && triplePans == 1,
                    "논리 3단계 세 접시 2개·한 접시 3개");
        }
        check(used.equals(Set.copyOf(view.choices())), "모든 저울 물체가 정답 비교 후보와 연결");
    }

    private static void verifySpatial(StarterAssessmentService.QuestionView view) {
        check(view.choices().size() == 3, "공간지각 보기 3개");
        String targetShape = part(view.target(), 1);
        int turn = Integer.parseInt(view.prompt().replaceAll("\\D+", ""));
        if (view.difficulty() == 1) {
            check(List.of("정삼각형", "사각형").contains(targetShape)
                    && List.of(90, 180).contains(turn), "공간 1단계 도형·각도");
        } else if (view.difficulty() == 2) {
            check(List.of("정삼각형", "사각형", "별", "반원").contains(targetShape)
                    && List.of(90, 180, 270).contains(turn), "공간 2단계 도형·각도");
        } else {
            check(List.of("곰인형", "집", "자동차", "초승달").contains(targetShape)
                    && List.of(90, 180, 270).contains(turn), "공간 3단계 사물·각도");
        }
        check(view.choices().stream().map(value -> part(value, 2)).distinct().count() == 3,
                "공간 회전 보기 각도 중복 없음");
        checkThreePartSpec(view.target());
        view.choices().forEach(StarterAssessmentCheck::checkThreePartSpec);
    }

    private static void verifyMemory(StarterAssessmentService.QuestionView view) {
        int expectedLength = switch (view.difficulty()) {
            case 1 -> 3;
            case 2 -> 5;
            case 3 -> 7;
            default -> throw new AssertionError();
        };
        check(sequence(view.stimulus()).size() == expectedLength,
                "기억 난이도별 3·5·7자리");
        check(view.inputLength() == expectedLength, "기억 제시 중에도 입력칸 길이 제공");
        check(view.choices().isEmpty() && view.target().isEmpty(), "기억 제시 중 보기 숨김");
    }

    private static void verifyAttention(StarterAssessmentService.QuestionView view) {
        int[][] ranges = {{3, 5}, {6, 8}, {9, 11}};
        check(view.sceneItems().size() >= ranges[view.difficulty() - 1][0]
                && view.sceneItems().size() <= ranges[view.difficulty() - 1][1],
                "주의 난이도별 상단 도형 수");
        check(view.choices().size() == 3 && view.target().isEmpty(), "주의 보기 3개·정답 target 비노출");
        check(view.sceneItems().stream().map(StarterAssessmentCheck::identity).distinct().count()
                == view.sceneItems().size(), "주의 상단 색·모양 중복 없음");
        long present = view.choices().stream().filter(view.sceneItems()::contains).count();
        check(present == 1, "주의 보기 중 상단에 있는 도형 하나");
        view.sceneItems().forEach(StarterAssessmentCheck::checkThreePartSpec);
        view.choices().forEach(StarterAssessmentCheck::checkThreePartSpec);
        checkEquilateralTriangleNames(view.sceneItems(), "주의 장면");
        checkEquilateralTriangleNames(view.choices(), "주의 보기");
    }

    private static void verifyFlexibility(StarterAssessmentService.QuestionView view) {
        check(view.choices().size() == 3 && !view.target().isBlank(),
                "사고전환 예시 도형·보기 3개");
        boolean colorQuestion = view.prompt().endsWith("색깔은?");
        check(colorQuestion == (view.questionNumber() % 2 == 1), "사고전환 색·모양 질문 교대");
        if (view.difficulty() >= 2 && colorQuestion) {
            check(view.choices().stream().map(value -> part(value, 1)).distinct().count() == 3,
                    "사고전환 2·3단계 색 문제의 보기 모양 모두 다름");
        }
        if (view.difficulty() >= 2 && !colorQuestion) {
            check(view.choices().stream().map(value -> part(value, 0)).distinct().count() == 3,
                    "사고전환 2·3단계 모양 문제의 보기 색 모두 다름");
        }
        if (view.difficulty() == 3 && colorQuestion) {
            Set<String> colors = view.choices().stream().map(value -> part(value, 0))
                    .collect(java.util.stream.Collectors.toSet());
            check(List.of(
                    Set.of("빨강", "주황", "노랑"),
                    Set.of("초록", "청록", "민트"),
                    Set.of("파랑", "남색", "하늘")).contains(colors),
                    "사고전환 3단계 유사색 계열");
        }
        if (view.difficulty() == 3 && !colorQuestion) {
            Set<String> shapes = view.choices().stream().map(value -> part(value, 1))
                    .collect(java.util.stream.Collectors.toSet());
            Set<Integer> rotations = view.choices().stream()
                    .map(value -> Integer.valueOf(part(value, 2)))
                    .collect(java.util.stream.Collectors.toSet());
            boolean polygon = shapes.equals(Set.of("사각형", "오각형", "육각형"));
            boolean triangle = shapes.equals(Set.of("정삼각형"))
                    && rotations.equals(Set.of(0, 90, 180));
            boolean round = shapes.equals(Set.of("원", "반원", "초승달"));
            check(polygon || triangle || round, "사고전환 3단계 모양 계열");
        }
        checkThreePartSpec(view.target());
        view.choices().forEach(StarterAssessmentCheck::checkThreePartSpec);
        checkEquilateralTriangleNames(
                java.util.stream.Stream.concat(
                        java.util.stream.Stream.of(view.target()), view.choices().stream()).toList(),
                "사고전환");
    }

    private static void checkEquilateralTriangleNames(List<String> values, String context) {
        check(values.stream().map(value -> part(value, 1))
                        .filter(shape -> shape.contains("삼각"))
                        .allMatch("정삼각형"::equals),
                context + " 삼각형을 정삼각형으로 통일");
    }

    private static void checkDeadlineAndDuplicateProtection() {
        AtomicLong refreshedTime = new AtomicLong();
        StarterAssessmentService refreshed = new StarterAssessmentService(
                refreshedTime::get, new Random(3));
        StarterAssessmentService.QuestionView expiredView = refreshed.current();
        refreshedTime.set(30_000_000_000L);
        check(refreshed.refresh() == StarterAssessmentService.RefreshStatus.AREA_ADVANCED,
                "화면 갱신에서 30초 분야 전환");
        check(refreshed.submitPair(expiredView.id(), mathAnswer(expiredView))
                == StarterAssessmentService.SubmissionStatus.AREA_EXPIRED,
                "화면이 먼저 전환한 뒤의 마감 입력도 상태로 거부");

        AtomicLong time = new AtomicLong();
        StarterAssessmentService service = new StarterAssessmentService(time::get, new Random(4));
        StarterAssessmentService.QuestionView first = service.current();
        List<Integer> answer = mathAnswer(first);
        time.set(29_999_000_000L);
        StarterAssessmentService.QuestionView nearDeadline = service.current();
        check(nearDeadline.id().equals(first.id()) && nearDeadline.remainingMillis() == 1,
                "29,999ms에도 같은 문제와 남은 시간 유지");
        check(service.current().id().equals(first.id()) && service.current().remainingMillis() == 1,
                "current 반복 조회가 분야 타이머를 초기화하지 않음");
        check(service.submitPair(first.id(), answer)
                == StarterAssessmentService.SubmissionStatus.ACCEPTED, "29,999ms 제출 수락");
        reject(() -> service.submitPair(first.id(), answer), "중복 문제 ID 거부");

        StarterAssessmentService.QuestionView pending = service.current();
        time.set(30_000_000_000L);
        check(service.submitPair(pending.id(), mathAnswer(pending))
                == StarterAssessmentService.SubmissionStatus.AREA_EXPIRED,
                "30초 경계 제출은 점수 없이 다음 분야로 전환");
        check(service.isAwaitingAreaConfirmation()
                && service.areaSummary().reason() == StarterAssessmentService.AreaEndReason.TIME_EXPIRED,
                "마감 뒤 결과 확인 대기와 종료 이유");
        reject(service::current, "결과 확인 중에는 다음 문제 노출 차단");
        time.addAndGet(90_000_000_000L);
        check(service.refresh() == StarterAssessmentService.RefreshStatus.UNCHANGED
                && service.areaSummary().result().attemptedCount() == 1,
                "안내를 오래 읽어도 다음 분야 만료·결과 변경 없음");
        service.confirmArea();
        check(service.current().remainingMillis() == 30_000, "확인 버튼부터 다음 분야 30초 시작");
        reject(service::confirmArea, "결과 확인 중복 요청 거부");
        check(service.responses().size() == 1 && service.current().areaId().equals("logic"),
                "마감 문제 미집계·다음 분야 시작");

        for (int area = 1; area < 6; area++) {
            time.addAndGet(30_000_000_000L);
            StarterAssessmentService.RefreshStatus status = service.refresh();
            check(status == (area == 5 ? StarterAssessmentService.RefreshStatus.COMPLETE
                    : StarterAssessmentService.RefreshStatus.AREA_ADVANCED),
                    "응답 없는 분야 시간 종료 " + area);
            service.confirmArea();
        }
        AssessmentResult result = service.result();
        check(result.areas().getFirst().attemptedCount() == 1
                && result.areas().subList(1, 6).stream().allMatch(area -> area.attemptedCount() == 0),
                "0회 제출 분야도 결과 생성");
        check(result.areas().subList(1, 6).stream().noneMatch(AssessmentResult.AreaResult::hasResponses)
                && !result.practiceTitles().contains("기억력"),
                "응답 없는 분야를 기록 부재로 구분하고 연습 추천에서 제외");

        AtomicLong memoryTime = new AtomicLong();
        StarterAssessmentService memory = new StarterAssessmentService(
                memoryTime::get, new Random(5));
        for (int area = 0; area < 3; area++) {
            memoryTime.addAndGet(30_000_000_000L);
            check(memory.refresh() == StarterAssessmentService.RefreshStatus.AREA_ADVANCED,
                    "기억 분야 전까지 시간 만료 이동 " + area);
            memory.confirmArea();
        }
        check(memory.current().areaId().equals("memory"), "기억 분야 진입");
        memoryTime.addAndGet(29_999_000_000L);
        check(memory.current().remainingMillis() == 1
                && memory.current().phase() == StarterAssessmentService.Phase.ANSWER,
                "기억 제시 2초도 분야 30초에 포함");
        memoryTime.addAndGet(1_000_000L);
        check(memory.refresh() == StarterAssessmentService.RefreshStatus.AREA_ADVANCED,
                "기억 분야 정확히 30초에 종료");
    }

    private static void checkCorrectAnswerProgression() {
        AtomicLong time = new AtomicLong();
        StarterAssessmentService service = new StarterAssessmentService(time::get, new Random(9));
        for (int question = 0; question < 2; question++) {
            StarterAssessmentService.QuestionView view = service.current();
            List<Integer> correct = mathAnswer(view);
            List<Integer> wrong = firstWrongPair(view, correct);
            service.submitPair(view.id(), wrong);
        }
        check(service.current().difficulty() == 1 && service.current().solvedCount() == 0
                && service.current().attemptedCount() == 2,
                "오답 두 개만으로는 1단계 유지");

        StarterAssessmentService.QuestionView firstCorrect = service.current();
        submitCorrect(service, firstCorrect);
        check(service.current().difficulty() == 1 && service.current().solvedCount() == 1,
                "1단계 첫 정답 뒤 난이도 유지");

        StarterAssessmentService.QuestionView interveningWrong = service.current();
        service.submitPair(interveningWrong.id(), firstWrongPair(
                interveningWrong, mathAnswer(interveningWrong)));
        check(service.current().difficulty() == 1 && service.current().solvedCount() == 1,
                "오답이 단계 정답 누적을 지우지 않음");

        submitCorrect(service, service.current());
        check(service.current().difficulty() == 2 && service.current().solvedCount() == 2,
                "1단계 누적 정답 두 개 뒤 2단계 승급");

        submitCorrect(service, service.current());
        StarterAssessmentService.QuestionView secondLevelWrong = service.current();
        service.submitPair(secondLevelWrong.id(), firstWrongPair(
                secondLevelWrong, mathAnswer(secondLevelWrong)));
        check(service.current().difficulty() == 2 && service.current().solvedCount() == 3,
                "2단계 첫 정답과 오답 뒤 난이도 유지");

        submitCorrect(service, service.current());
        check(service.current().areaId().equals("math") && service.current().difficulty() == 3
                && service.current().solvedCount() == 4
                && service.current().attemptedCount() == 8,
                "2단계 추가 누적 정답 두 개 뒤 3단계 승급");
    }

    private static void checkSkipArea() {
        AtomicLong time = new AtomicLong();
        StarterAssessmentService service = new StarterAssessmentService(time::get, new Random(19));
        StarterAssessmentService.QuestionView first = service.current();
        reject(() -> service.skipArea(first.id()), "1단계에서는 분야 건너뛰기 거부");
        for (int question = 0; question < 4; question++) {
            StarterAssessmentService.QuestionView view = service.current();
            submitCorrect(service, view);
        }
        StarterAssessmentService.QuestionView pending = service.current();
        int responseCount = service.responses().size();
        check(pending.difficulty() == 3
                && service.skipArea(pending.id()) == StarterAssessmentService.SubmissionStatus.ACCEPTED,
                "3단계에서 다음 분야로 건너뛰기");
        check(service.isAwaitingAreaConfirmation()
                && service.areaSummary().reason() == StarterAssessmentService.AreaEndReason.SKIPPED,
                "분야 건너뛰기 결과 확인 대기");
        reject(() -> service.skipArea(pending.id()), "확인 전 중복 건너뛰기 거부");
        service.confirmArea();
        check(service.responses().size() == responseCount && service.current().areaId().equals("logic"),
                "건너뛴 현재 문제는 응답에 미집계");
        reject(() -> service.skipArea(pending.id()), "이전 분야 문제 ID로 건너뛰기 거부");
    }

    private static void checkPresentationMode() {
        AtomicLong time = new AtomicLong();
        StarterAssessmentService normal = new StarterAssessmentService(time::get, new Random(31));
        check(!normal.isPresentation(), "일반 평가는 발표 세션이 아님");
        reject(() -> normal.skipPresentationArea(normal.current().id()),
                "일반 테스트에서 발표용 스킵 차단");
        reject(() -> normal.enablePresentation(4), "발표 시작 난이도 범위");
        StarterAssessmentService service = new StarterAssessmentService(time::get, new Random(31));
        service.enablePresentation(2);
        check(service.isPresentation(), "연습 시작 이후 발표 상태 공유");
        check(service.isPracticing() && service.current().difficulty() == 2
                && service.current().remainingMillis() == 30_000,
                "발표용 연습 문제 2단계로 시작");
        reject(service::beginTimedArea, "연습 완료 전 본 평가 시작 차단");
        time.addAndGet(120_000_000_000L);
        check(service.refresh() == StarterAssessmentService.RefreshStatus.UNCHANGED
                && service.isPracticing() && service.current().difficulty() == 2,
                "연습 중에는 30초가 지나도 만료되지 않음");
        String practicedId = service.current().id();
        submitCorrect(service, service.current());
        check(service.practiceOutcome() == StarterAssessmentService.PracticeOutcome.CORRECT
                && service.responses().isEmpty(), "연습 정답은 실제 기록에 합산하지 않음");
        reject(service::current, "연습 완료 후 평가 문제 조회 차단");
        reject(() -> service.submitPair(practicedId, List.of(0, 1)),
                "연습 문제 중복 제출 차단");
        service.beginTimedArea();
        var first = service.current();
        check(service.isPresentation(), "30초 본 평가에서도 발표 상태 유지");
        check(!service.isPracticing() && first.difficulty() == 2
                && first.remainingMillis() == StarterAssessmentService.AREA_DURATION_MILLIS
                && !first.id().equals(practicedId), "연습 후 새 문제·타이머 리셋");
        check(service.skipPresentationArea(first.id()) == StarterAssessmentService.SubmissionStatus.ACCEPTED
                && service.areaSummary().result().attemptedCount() == 0
                && service.responses().isEmpty(), "발표용 1단계 제한 없이 전체 분야 스킵·미응답 보존");

        service.confirmArea();
        check(service.isPracticing() && service.current().areaId().equals("logic")
                && service.current().difficulty() == 2, "다음 분야도 연습부터 시작");
        service.skipPractice();
        reject(service::skipPractice, "같은 연습 중복 건너뛰기 차단");
        check(service.practiceOutcome() == StarterAssessmentService.PracticeOutcome.SKIPPED
                && service.responses().isEmpty(), "연습 스킵도 평가 기록 제외");
        time.addAndGet(90_000_000_000L);
        service.beginTimedArea();
        check(service.current().remainingMillis() == 30_000,
                "연습 결과 확인 시간은 본 평가에 포함하지 않음");
        submitCorrect(service, service.current());
        check(service.responses().size() == 1 && service.responses().getFirst().difficulty() == 2
                && !service.isAwaitingAreaConfirmation(), "본 평가 응답만 기록");
        var pending = service.current();
        service.skipPresentationArea(pending.id());
        check(service.areaSummary().result().attemptedCount() == 1
                && service.areaSummary().result().correctCount() == 1,
                "분야 스킵 전 제출한 답만 유지");

        for (int area = 2; area < 6; area++) {
            service.confirmArea();
            check(service.isPracticing(), "모든 분야가 연습 화면을 거침 " + area);
            service.skipPractice();
            service.beginTimedArea();
            var next = service.current();
            check(next.difficulty() == 2, "모든 분야에서 선택 난이도 유지 " + area);
            service.skipPresentationArea(next.id());
        }
        check(service.isPresentation(), "전체 결과가 완성되어도 발표 상태 유지");
        check(service.isComplete() && service.responses().size() == 1
                && service.result().areas().size() == 6, "발표용 6개 분야 종료");
        check(service.result().areas().stream().mapToInt(AssessmentResult.AreaResult::attemptedCount).sum() == 1,
                "연습·스킵이 실제 평가 제출 수를 부풀리지 않음");
    }

    private static void checkSingleAreaStartingDifficulty() {
        for (String area : List.of("math", "logic", "spatial", "memory", "attention", "flexibility")) {
            for (int start = 1; start <= 3; start++) {
                AtomicLong time = new AtomicLong();
                var source = new StarterAssessmentService(time::get, new Random(81));
                var original = source.current();
                var game = source.singleArea(area, start);
                check(source.current().equals(original) && source.responses().isEmpty(),
                        "개별 게임의 난이도 선택은 전체 시작 테스트에 영향 없음");
                check(game.current().difficulty() == start && game.current().remainingMillis() == 30_000,
                        "여섯 분야 모두 선택한 난이도와 온전한 제한시간으로 시작");
                int expectedScore = 0;
                for (int question = 0; question < 6; question++) {
                    var view = game.current();
                    int expectedDifficulty = Math.min(3, start + question / 2);
                    check(view.difficulty() == expectedDifficulty, "선택한 난이도부터 정답 두 개마다 승급");
                    verifyQuestion(view);
                    if (area.equals("memory")) {
                        check(view.phase() == StarterAssessmentService.Phase.MEMORIZE, "모든 시작 난이도의 기억 제시 보존");
                        time.addAndGet(2_000_000_000L);
                    }
                    time.addAndGet(500_000_000L);
                    submitCorrect(game, view);
                    expectedScore += StarterAssessmentService.scoreAnswer(expectedDifficulty, 500, true);
                    check(game.responses().getLast().difficulty() == expectedDifficulty,
                            "응답 기록에 실제 문제 난이도 보존");
                }
                time.addAndGet(30_000_000_000L);
                game.refresh();
                check(game.isComplete() && game.areaSummary().result().score() == expectedScore
                                && game.areaSummary().result().correctCount() == 6,
                        "선택 난이도별 실제 점수를 단일 분야 결과에 집계");
                check(source.singleArea(area).current().difficulty() == 1, "기존 개별 게임 API의 기본 난이도 유지");
                reject(() -> source.singleArea(area, 0), "시작 난이도 하한 검증");
                reject(() -> source.singleArea(area, 4), "시작 난이도 상한 검증");
            }
        }
    }

    private static void checkScoreFormula() {
        check(StarterAssessmentService.scoreAnswer(1, 0, true) == 150, "1단계 즉시 정답: 100 + 50점");
        check(StarterAssessmentService.scoreAnswer(2, 5_000, true) == 250, "2단계 5초 정답: 200 + 50점");
        check(StarterAssessmentService.scoreAnswer(3, 0, true) == 450, "3단계 즉시 정답: 300 + 150점");
        check(StarterAssessmentService.scoreAnswer(3, 10_000, true) == 300, "10초에는 기본점수만");
        check(StarterAssessmentService.scoreAnswer(3, 29_999, true) == 300, "늦게 풀어도 난이도 기본점수 유지");
        check(StarterAssessmentService.scoreAnswer(3, 0, false) == 0, "오답은 시간·난이도와 관계없이 0점");
        check(StarterAssessmentService.scoreAnswer(1, 500, true) == 148, "문항별 시간 보너스 반올림");
        check(StarterAssessmentService.scoreAnswer(2, 10_000, true) > StarterAssessmentService.scoreAnswer(1, 0, true),
                "빠른 쉬운 문제보다 어려운 문제의 기본점수가 큼");
        reject(() -> StarterAssessmentService.scoreAnswer(0, 0, true), "잘못된 난이도 거부");
        reject(() -> StarterAssessmentService.scoreAnswer(4, 0, true), "미지원 난이도 거부");
        reject(() -> StarterAssessmentService.scoreAnswer(1, -1, true), "음수 시간 거부");
    }

    private static void checkFinalScoreAdjustments() {
        var method = AssessmentScoreMethod.DIFFICULTY_TIME;
        List<String> areas = List.of("math", "logic", "spatial", "memory", "attention", "flexibility");
        List<Integer> expected = List.of(600, 450, 149, 600, 180, 100);
        for (int index = 0; index < areas.size(); index++) {
            String area = areas.get(index);
            check(method.finalScore(area, 1800) == expected.get(index), "1800 원점수의 분야별 환산: " + area);
            check(method.finalScore(area, 0) == 0, "0점 환산: " + area);
            check(AssessmentScoreMethod.LEGACY_PERCENT.finalScore(area, 100) == 100,
                    "이전 100점 기록은 환산하지 않음: " + area);
        }
        check(method.finalScore("math", 296) == 99
                && method.finalScore("math", 148) * 2 == 98, "문항마다 나누지 않고 최종 합계에서 한 번 반올림");
        check(method.finalScore("attention", 105) == 11, "최종점수 소수점은 반올림");
        check(method.finalScore("spatial", 1000) == 83, "공간은 정확히 8.3% 적용");
        AtomicLong clock = new AtomicLong();
        var service = new StarterAssessmentService(clock::get, new Random(41));
        check(service.current().finalScore() == 0, "응답 전 환산 누적점수 0점");
        for (int answered = 1; answered <= 2; answered++) {
            var question = service.current();
            clock.addAndGet(500_000_000L);
            service.submitPair(question.id(), mathAnswer(question));
            check(service.current().score() == 148 * answered
                    && service.current().finalScore() == (answered == 1 ? 49 : 99),
                    "진행 중 환산도 문항별 반올림을 누적하지 않음 " + answered);
        }
        var wrongQuestion = service.current();
        service.submitPair(wrongQuestion.id(), firstWrongPair(wrongQuestion, mathAnswer(wrongQuestion)));
        check(service.current().score() == 296 && service.current().finalScore() == 99,
                "오답 뒤 원점수·환산 누적점수 유지");
        clock.addAndGet(30_000_000_000L);
        service.refresh();
        check(service.areaSummary().result().score() == 296 && service.areaSummary().result().finalScore() == 99,
                "진행 중 표시와 최종 결과 일치·저장 원점수 유지");
        reject(() -> method.finalScore("unknown", 100), "알 수 없는 분야 환산 거부");
        reject(() -> method.finalScore("math", -1), "음수 원점수 환산 거부");
    }

    private static void checkMathChoiceVariety() {
        Set<List<Integer>> answerRanks = new HashSet<>();
        Set<Integer> targets = new HashSet<>();
        int eligibleQuestions = 0;
        int smallestPairAnswers = 0;
        boolean sawNearbyLargeChoice = false;
        for (int seed = 0; seed < 100; seed++) {
            var service = new StarterAssessmentService(() -> 0L, new Random(seed));
            for (int question = 0; question < 12; question++) {
                var view = service.current();
                verifyMath(view);
                int target = third(view.target());
                targets.add(target);
                List<Integer> counts = view.choices().stream().map(StarterAssessmentCheck::third).toList();
                List<Integer> sorted = counts.stream().sorted().toList();
                List<Integer> answer = mathAnswer(view);
                answerRanks.add(answer.stream().map(index -> sorted.indexOf(counts.get(index)))
                        .sorted().toList());
                if (target >= 6) {
                    eligibleQuestions++;
                    if (sorted.get(0) + sorted.get(1) == target) smallestPairAnswers++;
                }
                sawNearbyLargeChoice |= target < 10 && counts.stream()
                        .anyMatch(count -> count > target && count - target < 3);
                check(service.submitPair(view.id(), answer) == StarterAssessmentService.SubmissionStatus.ACCEPTED
                                && service.responses().getLast().correct(),
                        "다양한 크기 순위의 정답을 실제 서비스가 정답으로 판정");
            }
        }
        check(targets.containsAll(List.of(3, 9, 10, 19, 20)), "목표 수 경계까지 출제 검증");
        check(answerRanks.equals(Set.of(List.of(0, 1), List.of(0, 2), List.of(0, 3),
                List.of(1, 2), List.of(1, 3), List.of(2, 3))), "정답의 크기 순위 여섯 조합 모두 등장");
        check(smallestPairAnswers * 2 < eligibleQuestions,
                "작은 두 수만 고르는 전략으로 대부분의 문제를 맞힐 수 없음");
        check(sawNearbyLargeChoice, "목표 10 미만에서는 가까운 큰 보기도 출제");

        var preview = StarterAssessmentService.forPreview("math", () -> 0L);
        Set<List<Integer>> previewAnswerRanks = new HashSet<>();
        for (int question = 0; question < 3; question++) {
            var view = preview.current();
            verifyMath(view);
            check(preview.previewInputs().equals(mathAnswer(view)), "예시도 새 보기의 실제 정답을 선택");
            List<Integer> counts = view.choices().stream().map(StarterAssessmentCheck::third).toList();
            List<Integer> sorted = counts.stream().sorted().toList();
            previewAnswerRanks.add(preview.previewInputs().stream()
                    .map(index -> sorted.indexOf(counts.get(index))).sorted().toList());
            preview.submitPair(view.id(), preview.previewInputs());
        }
        check(previewAnswerRanks.size() >= 2, "세 문제 예시에서도 정답의 크기 순위가 달라짐");
    }

    private static void checkManySeeds() {
        boolean sawLeftHeavier = false;
        boolean sawRightHeavier = false;
        Set<Integer> levelTwoCompositeScalePositions = new HashSet<>();
        for (int seed = 0; seed < 20; seed++) {
            AtomicLong time = new AtomicLong();
            StarterAssessmentService service = new StarterAssessmentService(
                    time::get, new Random(seed));
            for (int area = 1; area <= 6; area++) {
                for (int question = 1; question <= 9; question++) {
                    StarterAssessmentService.QuestionView view = service.current();
                    check(view.areaNumber() == area && view.questionNumber() == question,
                            "다중 시드 문항 진행 " + seed + "-" + area + "-" + question);
                    verifyQuestion(view);
                    if (view.areaId().equals("logic")) {
                        for (int index = 0; index < view.sceneItems().size(); index++) {
                            LogicScale scale = logicScale(view.sceneItems().get(index));
                            sawLeftHeavier |= scale.leftHeavier();
                            sawRightHeavier |= !scale.leftHeavier();
                            if (view.difficulty() == 2
                                    && (scale.leftItems().size() > 1
                                            || scale.rightItems().size() > 1)) {
                                levelTwoCompositeScalePositions.add(index);
                            }
                        }
                    }
                    if (view.areaId().equals("memory")) {
                        time.addAndGet(2_000_000_000L);
                    }
                    check(submitCorrect(service, view)
                            == StarterAssessmentService.SubmissionStatus.ACCEPTED,
                            "다중 시드 정상 제출 " + seed + "-" + area + "-" + question);
                }
                StarterAssessmentService.QuestionView pending = service.current();
                check(pending.difficulty() == 3, "다중 시드 3단계 유지 " + seed + "-" + area);
                StarterAssessmentService.SubmissionStatus skipped = service.skipArea(pending.id());
                check(skipped == (area == 6 ? StarterAssessmentService.SubmissionStatus.COMPLETE
                        : StarterAssessmentService.SubmissionStatus.ACCEPTED),
                        "다중 시드 분야 종료 " + seed + "-" + area);
                service.confirmArea();
            }
            check(service.responses().size() == 54, "다중 시드 응답 집계 " + seed);
        }
        check(sawLeftHeavier && sawRightHeavier,
                "논리 저울의 무거운 접시가 좌우에 모두 등장");
        check(levelTwoCompositeScalePositions.size() > 1,
                "논리 저울 장면 순서가 문제마다 달라짐");
    }

    private static StarterAssessmentService.SubmissionStatus submitCorrect(
            StarterAssessmentService service, StarterAssessmentService.QuestionView view) {
        if (view.areaId().equals("math")) {
            return service.submitPair(view.id(), mathAnswer(view));
        }
        if (view.areaId().equals("memory")) {
            return service.submitSequence(view.id(), sequence(view.stimulus()));
        }
        return service.submit(view.id(), singleAnswer(view));
    }

    private static int singleAnswer(StarterAssessmentService.QuestionView view) {
        return switch (view.areaId()) {
            case "logic" -> logicAnswer(view);
            case "spatial" -> spatialAnswer(view);
            case "attention" -> attentionAnswer(view);
            case "flexibility" -> flexibilityAnswer(view);
            default -> throw new AssertionError("단일 선택 문제가 아닙니다.");
        };
    }

    private static List<Integer> mathAnswer(StarterAssessmentService.QuestionView view) {
        int target = third(view.target());
        for (int first = 0; first < view.choices().size(); first++) {
            for (int second = first + 1; second < view.choices().size(); second++) {
                if (third(view.choices().get(first)) + third(view.choices().get(second)) == target) {
                    return List.of(first, second);
                }
            }
        }
        throw new AssertionError("수학 정답 조합 없음");
    }

    private static List<Integer> firstWrongPair(StarterAssessmentService.QuestionView view,
            List<Integer> correct) {
        for (int first = 0; first < 4; first++) {
            for (int second = first + 1; second < 4; second++) {
                if (!List.of(first, second).equals(correct)) {
                    return List.of(first, second);
                }
            }
        }
        throw new AssertionError();
    }

    private static int logicAnswer(StarterAssessmentService.QuestionView view) {
        String answer = logicExtreme(view, true);
        return view.choices().indexOf(answer);
    }

    private static String logicExtreme(StarterAssessmentService.QuestionView view,
            boolean heaviest) {
        Set<String> knownHeavier = new HashSet<>();
        Set<String> knownLighter = new HashSet<>();
        for (String encoded : view.sceneItems()) {
            LogicScale scale = logicScale(encoded);
            if (scale.leftItems().size() != 1 || scale.rightItems().size() != 1) {
                continue;
            }
            String heavier = scale.leftHeavier()
                    ? scale.leftItems().getFirst() : scale.rightItems().getFirst();
            String lighter = scale.leftHeavier()
                    ? scale.rightItems().getFirst() : scale.leftItems().getFirst();
            knownHeavier.add(heavier);
            knownLighter.add(lighter);
        }
        Set<String> excluded = heaviest ? knownLighter : knownHeavier;
        List<String> candidates = view.choices().stream()
                .filter(choice -> !excluded.contains(choice)).toList();
        if (candidates.size() != 1) {
            throw new AssertionError("논리 최상·최하 물체를 하나로 추론할 수 없음: "
                    + view.sceneItems());
        }
        return candidates.getFirst();
    }

    private static LogicScale logicScale(String encoded) {
        int greater = encoded.indexOf('>');
        int less = encoded.indexOf('<');
        if ((greater >= 0) == (less >= 0)) {
            throw new AssertionError("저울 장면 형식: " + encoded);
        }
        int separator = greater >= 0 ? greater : less;
        List<String> left = logicItems(encoded.substring(0, separator));
        List<String> right = logicItems(encoded.substring(separator + 1));
        return new LogicScale(left, right, greater >= 0);
    }

    private static List<String> logicItems(String encoded) {
        List<String> items = List.of(encoded.split(",", -1));
        if (items.isEmpty() || items.stream().anyMatch(String::isBlank)) {
            throw new AssertionError("저울 접시 물체 형식: " + encoded);
        }
        return items;
    }

    private static int spatialAnswer(StarterAssessmentService.QuestionView view) {
        int expected = (Integer.parseInt(part(view.target(), 2))
                + Integer.parseInt(view.prompt().replaceAll("\\D+", ""))) % 360;
        for (int index = 0; index < view.choices().size(); index++) {
            if (Integer.parseInt(part(view.choices().get(index), 2)) == expected) {
                return index;
            }
        }
        throw new AssertionError("공간 정답 없음");
    }

    private static int attentionAnswer(StarterAssessmentService.QuestionView view) {
        for (int index = 0; index < view.choices().size(); index++) {
            if (view.sceneItems().contains(view.choices().get(index))) {
                return index;
            }
        }
        throw new AssertionError("주의 정답 없음");
    }

    private static int flexibilityAnswer(StarterAssessmentService.QuestionView view) {
        int component = view.prompt().endsWith("색깔은?") ? 0 : 1;
        String expected = part(view.target(), component);
        int expectedRotation = Integer.parseInt(part(view.target(), 2));
        for (int index = 0; index < view.choices().size(); index++) {
            String choice = view.choices().get(index);
            if (part(choice, component).equals(expected)
                    && (component == 0 || Integer.parseInt(part(choice, 2)) == expectedRotation)) {
                return index;
            }
        }
        throw new AssertionError("사고전환 정답 없음");
    }

    private static List<Integer> sequence(String stimulus) {
        return java.util.Arrays.stream(stimulus.split("\\s*→\\s*"))
                .map(Integer::valueOf).toList();
    }

    private static int third(String encoded) {
        return Integer.parseInt(part(encoded, 2));
    }

    private static String identity(String encoded) {
        return part(encoded, 0) + "|" + part(encoded, 1);
    }

    private static String part(String encoded, int index) {
        String[] parts = encoded.split("\\|", -1);
        if (parts.length != 3) {
            throw new AssertionError("세 부분 장면 형식: " + encoded);
        }
        return parts[index];
    }

    private static void checkThreePartSpec(String encoded) {
        String[] parts = encoded.split("\\|", -1);
        check(parts.length == 3 && !parts[0].isBlank() && !parts[1].isBlank(),
                "색|대상|숫자 장면 형식");
        Integer.parseInt(parts[2]);
    }

    private static void immutable(List<?> values, String label) {
        try {
            values.clear();
            throw new AssertionError(label);
        } catch (UnsupportedOperationException expected) {
            checks++;
        }
    }

    private static void reject(Runnable action, String label) {
        try {
            action.run();
            throw new AssertionError(label);
        } catch (IllegalArgumentException | IllegalStateException expected) {
            check(true, label);
        }
    }

    private static void check(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError(label);
        }
        checks++;
    }
}
