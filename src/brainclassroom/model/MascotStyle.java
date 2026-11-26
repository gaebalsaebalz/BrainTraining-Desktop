package brainclassroom.model;

import java.util.List;

/** 기존 아바타 필드에 버전이 있는 꾸미기 코드를 저장해 예전 사용자 파일도 읽는다. */
public record MascotStyle(String clothes, String hair, String hat, String glasses) {
    public static final List<String> CLOTHES = List.of("cream", "brown", "overalls", "green", "black", "blue", "yellow", "gray");
    public static final List<String> HAIR = List.of("short", "parted", "curly", "bob",
            "long-straight", "long-wavy", "ponytail", "twin-tails");
    public static final List<String> HATS = List.of("none", "beret", "cap", "crown", "ribbon", "tiara", "flower", "nest");
    public static final List<String> GLASSES = List.of("none", "round", "oval", "half", "square", "rimless", "sun-round", "sun-square");
    public static final MascotStyle DEFAULT = new MascotStyle("yellow", "short", "none", "none");

    public MascotStyle {
        if (!CLOTHES.contains(clothes) || !HAIR.contains(hair) || !HATS.contains(hat) || !GLASSES.contains(glasses)) {
            throw new IllegalArgumentException("마스코트 꾸미기 선택을 확인해 주세요.");
        }
    }

    public String encode() { return "mascot-v2|" + clothes + "|" + hair + "|" + hat + "|" + glasses; }

    public static MascotStyle fromAvatar(String avatar) {
        if (avatar == null) throw new IllegalArgumentException("마스코트가 필요합니다.");
        if (List.of("곰", "토끼", "고양이", "여우").contains(avatar)) return DEFAULT;
        String[] parts = avatar.split("\\|", -1);
        if (parts.length == 5) {
            if (parts[0].equals("mascot-v2")) return new MascotStyle(parts[1], parts[2], parts[3], parts[4]);
            // 이전 수염 코드를 안경으로 해석하지 않는다. 다른 꾸미기는 그대로 유지한다.
            if (parts[0].equals("mascot-v1") && List.of("none", "mustache", "chin", "round").contains(parts[4])) {
                return new MascotStyle(parts[1], parts[2], parts[3], "none");
            }
        }
        throw new IllegalArgumentException("마스코트 형식을 확인해 주세요.");
    }

    public static String label(String category, String value) {
        return switch (category + ":" + value) {
            case "clothes:yellow" -> "노랑 폴로 셔츠";
            case "clothes:black" -> "검정 재킷";
            case "clothes:overalls" -> "파랑 멜빵";
            case "clothes:green" -> "초록 후드티";
            case "clothes:cream" -> "크림색 셔츠";
            case "clothes:brown" -> "갈색 코트";
            case "clothes:blue" -> "파랑 세일러 셔츠";
            case "clothes:gray" -> "회색 집업";
            case "hair:short" -> "짧은 머리";
            case "hair:parted" -> "옆가르마";
            case "hair:curly" -> "곱슬머리";
            case "hair:bob" -> "단발머리";
            case "hair:long-straight" -> "긴 생머리";
            case "hair:long-wavy" -> "긴 웨이브";
            case "hair:ponytail" -> "긴 포니테일";
            case "hair:twin-tails" -> "긴 양갈래";
            case "hat:none", "glasses:none" -> "없음";
            case "hat:beret" -> "베레모";
            case "hat:cap" -> "야구모자";
            case "hat:crown" -> "왕관";
            case "hat:ribbon" -> "리본";
            case "hat:tiara" -> "티아라";
            case "hat:flower" -> "꽃핀";
            case "hat:nest" -> "나뭇가지 까치집";
            case "glasses:round" -> "동그란 안경";
            case "glasses:oval" -> "타원 안경";
            case "glasses:half" -> "반테 안경";
            case "glasses:square" -> "네모 안경";
            case "glasses:rimless" -> "무테 안경";
            case "glasses:sun-round" -> "동그란 선글라스";
            case "glasses:sun-square" -> "네모 선글라스";
            default -> throw new IllegalArgumentException("알 수 없는 꾸미기 항목입니다.");
        };
    }

    public String description() {
        return label("clothes", clothes) + " · " + label("hair", hair) + " · 모자 "
                + label("hat", hat) + " · 안경 " + label("glasses", glasses);
    }
}
