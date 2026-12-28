package com.pla.smart_npc.ai;

import java.util.Map;
import java.util.regex.Pattern;

/** Translates common, explicit requests into the same syntax used by the server's action parser. */
final class AiLocalizedRequests {
    private static final Pattern SPANISH_ITEM = Pattern.compile(
            "^(?:(?:oye|bro|puedes|podrias) )*(dame|pasame|me das|me pasas|me prestas|picar?|minar?|juntar?|recolectar?|reunir|reune) "
            + "(?:(\\d{1,4}|un|una|uno|dos|tres|cuatro|cinco|seis|siete|ocho) )?(.+?)(?: (?:pls|por favor))?$");
    private static final Map<String, String> SPANISH_ITEMS = Map.ofEntries(
            Map.entry("pan", "bread"), Map.entry("panes", "bread"), Map.entry("manzana", "apple"), Map.entry("manzanas", "apple"),
            Map.entry("cuerda", "string"), Map.entry("hilo", "string"), Map.entry("antorchas", "torch"),
            Map.entry("pico de piedra", "stone_pickaxe"), Map.entry("pico de hierro", "iron_pickaxe"),
            Map.entry("diamante", "diamond"), Map.entry("diamantes", "diamond"),
            Map.entry("roca", "cobblestone"), Map.entry("adoquin", "cobblestone"), Map.entry("adoquines", "cobblestone"),
            Map.entry("piedra", "stone"), Map.entry("carbon", "coal"), Map.entry("hierro en bruto", "raw_iron"),
            Map.entry("cobre en bruto", "raw_copper"), Map.entry("oro en bruto", "raw_gold"), Map.entry("lingote de hierro", "iron_ingot"),
            Map.entry("madera", "oak_log"), Map.entry("tronco de roble", "oak_log"), Map.entry("troncos de roble", "oak_log"),
            Map.entry("tronco de abedul", "birch_log"), Map.entry("troncos de abedul", "birch_log"),
            Map.entry("tronco de abeto", "spruce_log"), Map.entry("troncos de abeto", "spruce_log"));
    private static final Map<String, String> ITEMS = Map.ofEntries(
            Map.entry("パン", "bread"), Map.entry("石", "stone"), Map.entry("丸石", "cobblestone"),
            Map.entry("石炭", "coal"), Map.entry("鉄", "raw_iron"), Map.entry("鉄鉱石", "raw_iron"),
            Map.entry("鉄の原石", "raw_iron"), Map.entry("鉄インゴット", "iron_ingot"),
            Map.entry("銅", "raw_copper"), Map.entry("銅の原石", "raw_copper"), Map.entry("金", "raw_gold"), Map.entry("金の原石", "raw_gold"),
            Map.entry("木", "oak_log"),
            Map.entry("オークの原木", "oak_log"), Map.entry("トウヒの原木", "spruce_log"), Map.entry("シラカバの原木", "birch_log"),
            Map.entry("サクラの原木", "cherry_log"), Map.entry("リンゴ", "apple"), Map.entry("糸", "string"),
            Map.entry("松明", "torch"), Map.entry("たいまつ", "torch"), Map.entry("ダイヤ", "diamond"), Map.entry("ダイヤモンド", "diamond"),
            Map.entry("돌", "stone"), Map.entry("石头", "stone"), Map.entry("石块", "stone"), Map.entry("đá", "stone"),
            Map.entry("조약돌", "cobblestone"), Map.entry("圆石", "cobblestone"), Map.entry("đá cuội", "cobblestone"),
            Map.entry("나무", "oak_log"), Map.entry("木头", "oak_log"), Map.entry("木材", "oak_log"),
            Map.entry("빵", "bread"), Map.entry("面包", "bread"), Map.entry("bánh mì", "bread"),
            Map.entry("실", "string"), Map.entry("线", "string"), Map.entry("chỉ", "string"), Map.entry("sợi chỉ", "string"),
            Map.entry("사과", "apple"), Map.entry("苹果", "apple"), Map.entry("táo", "apple"),
            Map.entry("횃불", "torch"), Map.entry("火把", "torch"), Map.entry("đuốc", "torch"),
            Map.entry("철괴", "iron_ingot"), Map.entry("铁锭", "iron_ingot"), Map.entry("thỏi sắt", "iron_ingot"),
            Map.entry("석탄", "coal"), Map.entry("煤炭", "coal"), Map.entry("煤", "coal"), Map.entry("than", "coal"),
            Map.entry("철", "raw_iron"), Map.entry("철 원석", "raw_iron"), Map.entry("粗铁", "raw_iron"), Map.entry("quặng sắt", "raw_iron"), Map.entry("sắt", "raw_iron"),
            Map.entry("구리", "raw_copper"), Map.entry("구리 원석", "raw_copper"), Map.entry("粗铜", "raw_copper"), Map.entry("quặng đồng", "raw_copper"), Map.entry("đồng", "raw_copper"),
            Map.entry("금", "raw_gold"), Map.entry("금 원석", "raw_gold"), Map.entry("粗金", "raw_gold"), Map.entry("quặng vàng", "raw_gold"), Map.entry("vàng", "raw_gold"),
            Map.entry("참나무 원목", "oak_log"), Map.entry("橡木原木", "oak_log"), Map.entry("gỗ sồi", "oak_log"), Map.entry("gỗ", "oak_log"),
            Map.entry("자작나무 원목", "birch_log"), Map.entry("白桦原木", "birch_log"), Map.entry("gỗ bạch dương", "birch_log"),
            Map.entry("원목", "oak_log"), Map.entry("原木", "oak_log"), Map.entry("다이아", "diamond"), Map.entry("钻石", "diamond"), Map.entry("kim cương", "diamond"));

    private static final String NUM = "\\d{1,4}|하나|한|두|세|네|다섯|여섯|일곱|여덟|一|两|二|俩|三|四|五|六|七|八|một|hai|ba|bốn|năm|sáu|bảy|tám|vài";
    private static final Pattern JAPANESE_ITEM = Pattern.compile("^(?:ねえ[、 ]*)?(.+?)(?:を|は)?\\s*"
            + "(?:(\\d{1,4}|[一二三四五六七八])\\s*(?:個|つ|本|枚|切れ)?)?(?:だけ|ちょっと|ちょい|少し)?\\s*"
            + "(ちょうだい|頂戴|くれない|くれる|ください|くれ|分けて|もらえる|もらっていい|"
            + "掘っといて|掘って|採って|採掘して|集めといて|集めて|伐って|切って)(?:くれる|くれ|ほしい|よ|ね|ー|くれない|くんない)?$");
    private static final Pattern KOREAN = Pattern.compile("^(?:나한테 |제발 )?(.+?)(?:을|를)?(?:\\s*(" + NUM + ")\\s*(?:개|조각|줄|가닥)?(?:만|씩)?\\s*| +)(?:좀 )?(줘|주라|줄래|주세요|주실래요|줄 수 있어|ㄱㄴ|캐줘|캐 줘|캐 주세요|캤으면 좋겠어|모아줘|모아 줘|모아 주세요|가져다줘|가져와 줘)$");
    private static final Pattern CHINESE = Pattern.compile("^(?:能不能|可以|能|请|帮我|给我|分我|借我|带点|来点)*(给我|分我|借我|带|挖|采|砍|收集|找)?\\s*(" + NUM + ")?\\s*(?:块|个|根|条|颗|组)?(.+?)(?:给我|行吗|好吗|呗|吧|可以吗|吗|嘛)?$");
    private static final Pattern VIETNAMESE = Pattern.compile("^(?:làm ơn )?(cho|đưa|mang|đào|đốn|chặt|kiếm|thu thập) (?:(?:mình|tui|tao|tôi|tớ|t) )?(" + NUM + ")?\\s*(?:(?:ổ|khúc|cục|thỏi|cái|sợi) )?(.+?)(?: (?:được không|giùm|với|nha|nhé|đi))?$");

    private AiLocalizedRequests() {}

    static String supply(String text) {
        if (!text.matches(".*(?:余ってる|持ってる人|誰か|谁|有人|有多余|有没有|ai có|ai cho|ai dư|ai tài trợ|xin .*tài trợ|có .+ không|있어|있음|남는|줄 사람|줄 분).*")
                || text.matches(".*\\d.*")) return null;
        if (text.matches(".*(?:方块|block|đồ xây|블록).*")) return "blocks";
        if (text.matches(".*(?:木头|木材|gỗ|나무).*") && !text.matches(".*(?:原木|gỗ sồi|gỗ bạch dương|원목).*")) return "wood";
        return ITEMS.keySet().stream().filter(text::contains).max(java.util.Comparator.comparingInt(String::length)).map(ITEMS::get).orElse(null);
    }

    // Only veto contradictions. Wording is always generated by the selected model.
    private static final java.util.regex.Pattern REFUSAL = java.util.regex.Pattern.compile(
            "(?iu)\\b(?:nah|nope|no(?! (?:problem|worries|sweat|big deal))|can['’]?t|cannot|won['’]?t|not (?:doing|now|today|dancing|sharing|giving|going)|maybe later|another time|i['’]?ll pass|không (?:thể|làm|muốn))\\b"
            + "|不行|不想|不能|没空|안 돼|못 해|싫어|無理|むり|やらない|あげない|やめとく|また今度|できない");
    private static final java.util.regex.Pattern LOCATION = java.util.regex.Pattern.compile(
            "(?iu)\\b(?:where|coords?|coordinates?|xyz|location|position|pos|đâu|tọa độ)\\b|在哪|哪里|坐标|哪儿|좌표|어디|どこ|座標|現在地");

    private static final java.util.regex.Pattern AGREEMENT = java.util.regex.Pattern.compile(
            "(?iu)^(?:yes|sure|yep|of course|here you go|take it|đồng ý|được thôi)\\b|^(?:当然可以|没问题|좋아|그래 줄게|いいよ|おっけ|了解|りょ|はいどうぞ)");

    private static final java.util.regex.Pattern NEAR_OR_TRAVELLING = java.util.regex.Pattern.compile(
            "(?iu)\\b(?:not (?:that |too )?far|nearby|on my way|omw|i['’]?m (?:here|coming|close)|không xa|đang đến)\\b|不远|马上到|안 멀|가는 중|近いよ|すぐ行く|今向かってる|遠くない");

    static boolean consistent(AiPlayerRequests.Offer offer, String text) {
        if (offer.outcome() == AiPlayerRequests.Decision.TOO_FAR && NEAR_OR_TRAVELLING.matcher(text).find()) return false;
        if (offer.outcome() == AiPlayerRequests.Decision.DECLINED || offer.outcome() == AiPlayerRequests.Decision.TOO_FAR)
            return !AGREEMENT.matcher(text).find() || REFUSAL.matcher(text).find();
        AiAction.Type type = offer.action().type();
        if (type == AiAction.Type.NONE) return true;
        if (type == AiAction.Type.ASK_COORDINATES) return LOCATION.matcher(text).find();
        return !REFUSAL.matcher(text).find();
    }

    static boolean negativeRequest(String text) {
        return text.matches(".*(?:하지 마|주지 마|캐지 마|모으지 마|안 줘도|不用给|不要给|别给|别挖|别砍|đừng cho|đừng đào|đừng kiếm|khỏi cho|しないで|やらないで|掘らないで|いらない|踊らないで|倒さないで|叩かないで).*");
    }

    static String canonical(String text) {
        if (negativeRequest(text)) return text;
        String spanish = spanishRequest(text);
        if (spanish != null) return spanish;
        String command = social(text);
        if (command != null) return command;

        var japanese = JAPANESE_ITEM.matcher(text);
        if (japanese.matches()) {
            String verb = switch (japanese.group(3)) {
                case "掘っといて", "掘って", "採って", "採掘して" -> "mine";
                case "集めといて", "集めて", "伐って", "切って" -> "gather";
                default -> "give me";
            };
            return item(text, verb, japanese.group(2), japanese.group(1));
        }
        var korean = KOREAN.matcher(text.replaceFirst("^(?:낚싯대 만들게|나) +", "").replaceAll("(?<=\\S)\\s*[ㅋㅎ]{2,}$", "").strip());
        if (korean.matches()) {
            String verb = korean.group(3);
            return item(text, verb.startsWith("캐") ? "mine" : verb.startsWith("모아") ? "gather" : "give me",
                    korean.group(2), korean.group(1));
        }
        var vietnamese = VIETNAMESE.matcher(text.replaceFirst("^(đào|đốn|chặt|kiếm|thu thập) (?:giúp|giùm) ", "$1 "));
        if (vietnamese.matches()) {
            String verb = switch (vietnamese.group(1)) {
                case "cho", "đưa", "mang" -> "give me";
                case "đào" -> "mine";
                default -> "gather";
            };
            return item(text, verb, vietnamese.group(2), vietnamese.group(3));
        }
        if (text.matches("^(?:能不能|可以|能|请|帮我|给我|分我|借我|带点|来点|挖|采|砍|收集|找).+")) {
            var chinese = CHINESE.matcher(text);
            if (chinese.matches()) {
                String verb = text.matches("^(?:能不能|可以|能|请|帮我)*挖.*") ? "mine"
                        : text.matches("^(?:能不能|可以|能|请|帮我)*(?:采|砍|收集|找).*") ? "gather" : "give me";
                String resource = chinese.group(3);
                if (!verb.equals("give me")) resource = switch (resource) {
                    case "铁", "铁矿" -> "粗铁";
                    case "金", "金矿" -> "粗金";
                    case "铜", "铜矿" -> "粗铜";
                    default -> resource;
                };
                return item(text, verb, chinese.group(2), resource);
            }
        }
        return text;
    }

    private static String spanishRequest(String text) {
        String normalized = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replaceFirst("^[¿¡]+", "");
        if (normalized.matches("(?:hacemos|armamos|formamos) (?:team|equipo)|(?:quieres|vamos a) hacer equipo")) return "wanna team up";
        if (normalized.matches("sigueme|ven conmigo")) return "follow me";
        if (normalized.matches("(?:oye )?ven (?:aca|aqui)|(?:te puedes|puedes) acercar(?: un poco)?")) return "come here";
        if (normalized.matches("pausa (?:tu|el) trabajo|deja de (?:trabajar|talar) un rato")) return "pause your work";
        if (normalized.matches("sigue con (?:lo tuyo|tu rutina|tu trabajo|lo que estabas haciendo)")) return "resume your usual work";
        var request = SPANISH_ITEM.matcher(normalized);
        if (!request.matches()) return null;
        String verb = switch (request.group(1)) {
            case "pica", "picar", "mina", "minar" -> "mine";
            case "junta", "juntar", "recolecta", "recolectar", "reunir", "reune" -> "gather";
            default -> "give me";
        };
        String label = request.group(3).replaceFirst("^(?:bloques? de |de )", "");
        if (verb.equals("mine")) {
            label = switch (label) {
                case "hierro", "mineral de hierro" -> "hierro en bruto";
                case "cobre", "mineral de cobre" -> "cobre en bruto";
                case "oro", "mineral de oro" -> "oro en bruto";
                default -> label;
            };
        }
        String item = SPANISH_ITEMS.get(label);
        if (item == null) return null;
        String count = request.group(2);
        if (count == null) count = "un";
        String quantity = switch (count) {
            case "un", "una", "uno" -> "1";
            case "dos" -> "2";
            case "tres" -> "3";
            case "cuatro" -> "4";
            case "cinco" -> "5";
            case "seis" -> "6";
            case "siete" -> "7";
            case "ocho" -> "8";
            default -> count;
        };
        return verb + " " + quantity + " " + item;
    }

    private static String item(String original, String verb, String count, String label) {
        label = label.strip();
        String key = ITEMS.get(label);
        if (key == null && label.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) key = label;
        if (key == null) return original;
        return verb + " " + quantity(count) + " " + key;
    }

    private static String quantity(String value) {
        if (value == null) return "1";
        return switch (value) {
            case "하나", "한", "一", "một" -> "1";
            case "두", "两", "二", "俩", "hai" -> "2";
            case "세", "三", "ba", "vài" -> "3";
            case "네", "四", "bốn" -> "4";
            case "다섯", "五", "năm" -> "5";
            case "여섯", "六", "sáu" -> "6";
            case "일곱", "七", "bảy" -> "7";
            case "여덟", "八", "tám" -> "8";
            default -> value;
        };
    }

    private static String social(String text) {
        text = text.replaceFirst("^(?:ねえ|ねぇ)[、 ]*", "");
        if (text.matches("(?:ちょっと|一回)?(?:ダンス(?:して|見せて)|踊って|踊ってみて|踊れる)(?:くれる|よ|くれ|ー|w+)?")) return "dance";
        if (text.matches("(?:ysm ?)?エモート(?:を)?(?:一個|一つ)?(?:やって|して|見せて|出して|使って)(?:よ|くれ|ー)?")) return "play an emote";
        if (text.matches("(?:一緒に)?(?:チーム(?:組む|組もう|組まない|組も|に入って|入る)|組まない|同じチームになろう|パーティー組も)(?:よ|ー|か)?")) return "wanna team up";
        if (text.matches("(?:俺に|私に|こっちに)?(?:ついてきて|ついて来て)")) return "follow me";
        if (text.matches("(?:こっち|ここ)(?:に)?(?:来て|きて|来れる|来てくれる)(?:よ|ー)?")) return "come here";
        if (text.matches("(?:一旦|ちょっと)?(?:作業|仕事)(?:を)?(?:止めて|やめて|中断して)")) return "pause your work";
        if (text.matches("(?:さっきの)?(?:作業|仕事)(?:を)?(?:続けて|再開して)")) return "resume your usual work";
        if (text.matches("やっぱいい|やっぱりいい|来なくていい|キャンセル|取り消し")) return "never mind";
        if (text.matches("(?:もう)?(?:戦うのやめよう|停戦しよ(?:う)?|仲直りしよ(?:う)?|ごめん)")) return "stop fighting";
        if (text.matches("(?:俺|私|僕)(?:を|と)(?:倒してみて|倒せる|攻撃して|殴って|戦おう|勝負しよう)")) return "fight me";

        if (text.matches("(?:춤(?: 이모트)?|댄스)(?: 좀| 한번| 한 번| 한 ?단)?(?: ?춰봐| ?춰줘| ?춰| ?보여줘| ?보여줄래| ?춰 주세요)(?: ㅋ+)?"
                + "|(?:能|可以|请)?(?:给我)?跳(?:个|段|一段)?舞(?:呗|吧|吗)?|nhảy(?: một đoạn)?(?: cho (?:tui |mình )?coi)?(?: đi| nha| nhé)?"))
            return "dance";
        if (text.matches("(?:ysm )?(?:이모트|감정표현)(?: 좀| 한번| 한 번)? (?:보여줘|해줘|해봐|보여줄래|해주세요)"
                + "|(?:能|可以|请)?(?:给我)?(?:做|放|表演|来)(?:个|一个)?(?:ysm ?)?(?:动作|表情)(?:吧|吗|呗)?"
                + "|(?:làm|chơi|bật|cho xem) (?:một |cái )?emote(?: đi| nha| nhé)?"))
            return "play an emote";
        if (text.matches("(?:우리 )?(?:팀 ?ㄱㄱ?|팀 할래|같이 팀 하자|같이 팀 할래|팀 ?하자|팀 할까요)"
                + "|(?:一起)?(?:组队|进我队)(?:吗|吧|呗)?|(?:lập|vào|chung) đội(?: không| đi| với tui| nhé| nha)?"))
            return "wanna team up";
        if (text.matches("(?:나 |저 )?따라와(?:요)?|跟我来|跟着我|(?:đi )?theo (?:tui|mình|tớ|tao|tôi)(?: đi| nha| nhé)?"))
            return "follow me";
        if (text.matches("(?:이쪽으로 |여기로 |여기 )와(?:줘| 줘|봐| 봐|요)?|(?:过来|来我这儿|来我这里)(?:吧|呗)?"
                + "|(?:qua|lại|đến) đây(?: đi| nha| nhé)?"))
            return "come here";
        if (text.matches("(?:작업|일) 잠깐 멈춰(?:줘| 줘)?|先停一下|先别干活|dừng làm(?: một chút| tí| đi)?"))
            return "pause your work";
        if (text.matches("(?:아까 )?하던 일 계속해(?:줘| 줘)?|继续干活|继续工作|làm tiếp(?: đi| nha| nhé)?"))
            return "resume your usual work";
        if (text.matches("(?:됐어 )?오지 마|取消|别来了|đừng qua(?: nữa)?|thôi khỏi qua"))
            return "never mind";
        if (text.matches("그만 싸우자(?: ㅈㅅ)?|싸우지 마|때리지 마|别打了|停手吧?|ngừng đánh(?: đi| nha| nhé)?|đừng đánh(?: nữa)?"))
            return "stop fighting";
        if (text.matches("나(?:랑|하고) 한 ?판 붙자|나(?:를)? (?:때려|죽여) 봐|来打我|打我吧|đánh (?:tao|tui|tớ|tôi)(?: đi| thử coi)"))
            return "fight me";
        if (text.matches("(?:저 |그 )?(?:좀비|스켈레톤|크리퍼|말|거북이)(?:를|을)?(?: 좀)? (?:잡아줘|잡아 줘|잡아봐|잡아 봐)")) {
            String mob;
            if (text.contains("좀비")) mob = "zombie";
            else if (text.contains("스켈레톤")) mob = "skeleton";
            else if (text.contains("크리퍼")) mob = "creeper";
            else if (text.contains("거북이")) mob = "turtle";
            else mob = "horse";
            return "kill that " + mob;
        }
        return null;
    }

    static boolean greeting(String text) {
        return text.matches("(?:ㅎㅇ+|안녕(?:하세요|하세여|안녕)?|하이|반가워|오랜만|こんにちは|こんちは|こん|やっほー|やほ|おはよ(?:う)?|こんばんは|おつ|久しぶり)(?: .{1,40})?");
    }

    static String coordinateReply(String text) {
        return text.replaceFirst("^(?:座標(?:は)?|ここは|今ここ|좌표(?:는|가)?|(?:나|저) (?:여기|지금)|我在|坐标(?:是)?|tui ở|mình ở|tọa độ(?: là)?)[ :]*", "")
                .replaceFirst("(?<=\\d)(?:だよ|にいる|です|야|임|입니다|这里|这儿| nha| nè)$", "");
    }
}
