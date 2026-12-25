package com.pla.smart_npc.ai;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Conservative shortcuts for explicit requests. Ordinary conversation still goes to the model. */
final class AiRequestText {
    private static final Pattern REQUEST = Pattern.compile(
            "^(?:(?:hey|yo|bro|please+|pls|plz|can you|could you|will you|would you) +)*"
            + "(give me|give us|spare|pass me|hand me|share|bring me|can i have|can i get|could i get|may i have|could i have"
            + "|mine|dig|gather|collect|chop(?: down)?|get me) +(.+)$");
    private static final Pattern QUANTITY = Pattern.compile("^(\\d+|one|two|three|four|five|six|seven|eight|a|an|some|any) +(.+)$");
    private static final Pattern SHORT = Pattern.compile("^((?:\\d+|one|two|three|four|five|six|seven|eight) +[a-z_: ]+) +(?:pls|please|plz)$");
    private static final Pattern COORDS = Pattern.compile("^(?:(?:i'm|im|i am|at|here|coords?|xyz|my coords are)[: ]+)*(?:x[: ]*)?(-?\\d{1,8})[, ]+(?:y[: ]*)?(-?\\d{1,4})[, ]+(?:z[: ]*)?(-?\\d{1,8})$");
    private static final Pattern LEAK = Pattern.compile("(?iu)\\b\\d+/\\d+\\s*t(?:icks?)?\\b|\\b\\d{3,}[a-z]{3,}\\b|\\b(?:goal_detail|current_goal|allowed_actions|interaction_result|recent_turns|minecraft:|silly summon)\\b|\\b\\d{3,} (?:bread|apples?|logs?|diamonds?|ingots?|blocks?|strings?)\\b");

    private AiRequestText() {}

    record Address(String name, String corrected, boolean ambiguous) {}
    private static final Pattern ADDRESS = Pattern.compile("(?iu)^(?:(?:hey|hello|hi|yo|bro|fuck you|please+)[ ,!]+)?@?([\\p{L}\\p{N}_]{4,18})(?![\\p{L}\\p{N}_])");

    static Address approximate(String text, java.util.List<String> names) {
        Matcher match = ADDRESS.matcher(text.stripLeading());
        if (!match.find()) return null;
        String word = match.group(1).toLowerCase(Locale.ROOT).replace("_", "");
        if (word.length() < 4 || word.matches("please|give|mine|help|kill|come|attack|what|where|some|stop|team|dance|could|would|collect|gather|follow")) return null;
        String winner = null;
        boolean ambiguous = false;
        int best = 2;
        for (String name : names) {
            String key = name.toLowerCase(Locale.ROOT).replace("_", "");
            if (key.length() < 4 || Math.abs(key.length() - word.length()) > 1) continue;
            int distance = key.equals(word) ? 0 : oneEdit(key, word) ? 1 : 2;
            if (distance == 2 || distance > best) continue;
            ambiguous = best == distance;
            best = distance;
            winner = name;
        }
        if (winner == null) return null;
        String trimmed = text.stripLeading();
        return new Address(winner, trimmed.substring(0, match.start(1)) + winner + trimmed.substring(match.end(1)), ambiguous);
    }

    private static boolean oneEdit(String a, String b) {
        if (a.length() > b.length()) return oneEdit(b, a);
        int i = 0;
        while (i < a.length() && a.charAt(i) == b.charAt(i)) i++;
        if (a.length() != b.length()) return a.substring(i).equals(b.substring(i + 1));
        if (i == a.length()) return true;
        return a.substring(i + 1).equals(b.substring(i + 1))
                || i + 1 < a.length() && a.charAt(i) == b.charAt(i + 1) && a.charAt(i + 1) == b.charAt(i)
                && a.substring(i + 2).equals(b.substring(i + 2));
    }

    static boolean unnatural(String line) {
        return LEAK.matcher(line).find();
    }

    static String normalize(String message) {
        return java.text.Normalizer.normalize(message, java.text.Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).strip().replaceAll("[?!.？！。]+$", "").replaceAll("\\s+", " ").strip();
    }

    static Pattern addressee(String name) {
        return Pattern.compile("(?iu)(?<![\\p{L}\\p{N}_])@?" + Pattern.quote(name) + "(?:\uc57c|\uc544|\ub2d8|さん|くん|ちゃん)?(?![\\p{L}\\p{N}_])");
    }

    static String withoutName(String text, String name) {
        return addressee(name).matcher(text).replaceFirst(" ")
                .replaceAll("^[,、 !]+|[,、 !]+$", "").replaceAll("[, ]+", " ").strip();
    }

    static boolean emote(String text) {
        return text.matches("(?:(?:can you|could you|would you|yo|hey|please+|pls|plz|do it now|just) +)*(?:dance|(?:do|play|show me|use) (?:[a-z]+ ){0,4}(?:emote|dance)|emote)(?: for me)?(?: (?:now|please|pls|plz))?");
    }

    static boolean team(String text) {
        return text.matches("(?:hey |yo )?(?:(?:can we|wanna|want to|let's|lets|please|can you) )?(?:team up|join my team|team up with me)(?: please| pls)?");
    }

    static boolean challenge(String text) {
        return text.matches("(?:(?:fuck you|hey|yo|bro|please|pls|can you|could you|try to|come|just) +)*(?:kill|attack|hit|fight) me(?: (?:now|right now|pls|please|then|bro))*");
    }

    static int[] coordinates(String text) {
        Matcher match = COORDS.matcher(text);
        if (!match.matches()) return null;
        return new int[]{Integer.parseInt(match.group(1)), Integer.parseInt(match.group(2)), Integer.parseInt(match.group(3))};
    }

    static boolean conversationOnly(String text) {
        return text.contains("$") || text.matches(".*\\b(?:money|cash|dollars?|bucks?|don't|dont|do not|never|won't|can't)\\b.*");
    }

    /** Only for an NPC's own server_request event. Ordinary public chatter never authorizes a gift. */
    static AiAction supplyRequest(String message) {
        String text = normalize(message).replaceFirst("[？。！]+$", "")
                .replaceFirst(", (?:damn|for fuck's sake)$", "").replaceFirst("\\bfucking +", "");
        if (conversationOnly(text) || AiLocalizedRequests.negativeRequest(text)) return null;
        AiAction direct = item(AiLocalizedRequests.canonical(text));
        if (direct != null) return direct.type() == AiAction.Type.GIVE_ITEM ? direct : null;
        String localized = AiLocalizedRequests.supply(text);
        if (localized != null) return item("give me " + localized);
        text = text.replaceFirst("^(?:yo guys|yo|hey|guys|bro|hey guys)[, ]+", "")
                .replaceFirst("(?:,? (?:anyone|anybody|going|guys|please|pls|plz|for me|rn|lol))+$", "");
        String what = text.replaceFirst("^(?:(?:anyone|anybody|someone|somebody|who|who's|you) (?:has|got|have|sharing|can spare|can give me)|any|got|spare|i need|need|i could use|could use|can someone give me) +", "");
        if (what.equals(text)) return null;
        what = what.replaceFirst("^(?:(?:a few|any|some|extra|spare|more|a little) +)+", "");
        if (what.matches(".*\\b(?:help|advice|time|weather|rain|team|stuff|anything|something|items?)\\b.*") && !what.equals("building stuff")) return null;
        return item("give me " + (what.matches("building (?:supplies|stuff|shit)") ? "blocks" : what));
    }

    static AiAction item(String text) {
        if (conversationOnly(text)) return null;
        Matcher shortForm = SHORT.matcher(text);
        if (shortForm.matches()) text = "give me " + shortForm.group(1);
        Matcher request = REQUEST.matcher(text);
        if (!request.matches()) return null;
        String verb = request.group(1);
        String item = request.group(2).replaceFirst("(?: (?:for (?:us|me|a rod)|from your bag|please|pls|plz|now))+$", "");
        if (verb.equals("mine")) item = item.replaceFirst("^enough [a-z ]+ for ", "");
        Matcher amount = QUANTITY.matcher(item);
        int count = 1;
        if (amount.matches()) {
            count = switch (amount.group(1)) {
                case "one", "a", "an", "some", "any" -> 1;
                case "two" -> 2;
                case "three" -> 3;
                case "four" -> 4;
                case "five" -> 5;
                case "six" -> 6;
                case "seven" -> 7;
                case "eight" -> 8;
                default -> amount.group(1).length() > 3 ? 1000 : Integer.parseInt(amount.group(1));
            };
            item = amount.group(2);
        }
        if (!item.matches("[a-z0-9_: ./+-]+") || item.matches("(?:a )?(?:little )?(?:wave|hand|hint|minute|second|chance|break|help|advice|hug|coordinates|coords).*")) return null;
        String key = item.replace(' ', '_');
        if (verb.matches("mine|dig|gather|collect|chop.*")) {
            String mineral = key.replaceFirst("^minecraft:", "").replaceFirst("_ores?$", "").replaceFirst("^raw_", "");
            if (mineral.matches("copper|iron|gold")) mineral = "raw_" + mineral;
            if (mineral.matches("cobble|cobblestones")) mineral = "cobblestone";
            if (mineral.equals("stones")) mineral = "stone";
            if (!verb.startsWith("chop") && (verb.equals("mine") || verb.equals("dig")
                    || mineral.matches("stone|cobblestone|coal|raw_iron|raw_copper|raw_gold"))) {
                return new AiAction(AiAction.Type.MINE_RESOURCE, null, "minecraft:" + mineral, count);
            }
            key = key.replaceFirst("_(?:logs?|wood)$", "_log");
            if (key.matches("logs?|wood|trees?")) key = "oak_log";
            if (!key.contains(":")) key = "minecraft:" + key;
            return new AiAction(AiAction.Type.GATHER_ITEM, null, key, count);
        }
        return new AiAction(AiAction.Type.GIVE_ITEM, "PLAYER", key, count);
    }
}
