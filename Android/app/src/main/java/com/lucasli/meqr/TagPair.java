package com.lucasli.meqr;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class TagPair {
    static final String CP = "CP", CB = "CB";
    private static final String LOCAL_CN = "local-cn";
    private static final Pattern CN_SEPARATORS = Pattern.compile("[^\\p{L}\\p{Nd}]");
    private static final List<String> SENSITIVE_CN_TERMS = Arrays.asList("儿童色情", "幼女色情", "幼童色情", "强奸", "強姦", "轮奸", "輪姦", "纳粹万岁", "納粹萬歲", "希特勒万岁", "希特勒萬歲", "childporn", "heilhitler", "児童ポルノ", "レイプ");
    private static final String SEKAI = "ip-project-sekai", BANDORI = "ip-bandori", VOCALOID = "ip-vocaloid";
    private static final String ENSEMBLE = "ip-ensemble-stars";
    private static final List<String> VOCALOID_CROSSOVER_IDS = Arrays.asList(
            "tag-0029", "tag-0352", "tag-0353", "tag-0354", "tag-0355", "tag-0356");
    private static final int[] SURNAME_LENGTHS = {2, 2, 2, 3, 2, 2, 2, 3, 3, 2, 2, 2, 2, 1, 2, 2, 2, 3, 2, 2};
    // 偶像梦幻祭角色姓氏长度（tag-0576 HiMERU 为单名，不截断）
    private static final java.util.Map<String, Integer> ENSEMBLE_SURNAMES = ensembleSurnames();

    private static java.util.Map<String, Integer> ensembleSurnames() {
        java.util.Map<String, Integer> map = new java.util.HashMap<>();
        int[] ids = {406, 407, 408, 409, 410, 411, 412, 413, 414, 415, 416, 417, 486, 490,
                558, 559, 560, 561, 562, 563, 564, 565, 566, 567, 568, 569, 570, 571, 572, 573, 574, 575,
                577, 578, 579, 580, 581, 582, 583, 584, 585, 586, 587, 588, 589, 590, 591, 592, 593, 594,
                595, 596, 597, 598, 599, 600};
        int[] lengths = {2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2,
                3, 3, 2, 2, 2, 2, 2, 2, 2, 2, 2, 1, 1, 1, 2, 2, 1, 1,
                2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 3, 2, 2,
                2, 2, 2, 2, 2, 2};
        for (int index = 0; index < ids.length; index++) {
            map.put(String.format(Locale.ROOT, "tag-%04d", ids[index]), lengths[index]);
        }
        return java.util.Collections.unmodifiableMap(map);
    }
    private static final String[] LANGUAGES = {I18n.ZH_HANS, I18n.ZH_HANT_HK, I18n.ZH_HANT_TW, I18n.EN, I18n.JA};
    private static final String[] NAME_KEYS = {"zhHans", "zhHantHK", "zhHantTW", "en", "ja"};
    final String kind;
    final Member left, right;

    private TagPair(String kind, Member left, Member right) {
        this.kind = kind;
        this.left = left;
        this.right = right;
    }

    static final class Member {
        final String catalogID;
        private final String categoryID;
        private final String[] names;
        private final int color;

        Member(String catalogID, String[] names, int color, String categoryID) {
            this.catalogID = catalogID;
            this.categoryID = categoryID;
            this.names = names.clone();
            this.color = color;
        }

        String display(String language, boolean fullName) {
            RemoteTagCatalog.Entry entry = RemoteTagCatalog.entryByID(catalogID);
            int locale = 0;
            for (int index = 0; index < LANGUAGES.length; index++) if (LANGUAGES[index].equals(language)) locale = index;
            String full = entry == null ? names[locale] : entry.display(language);
            int characterIndex = sekaiCharacterIndex(catalogID);
            Integer ensembleLength = ENSEMBLE_SURNAMES.get(catalogID);
            if (fullName || (characterIndex < 0 && ensembleLength == null)) return full;
            if (I18n.EN.equals(language)) return full.split(" ")[0];
            int count = characterIndex >= 0 ? SURNAME_LENGTHS[characterIndex] : ensembleLength;
            return full.substring(full.offsetByCodePoints(0, Math.min(count, full.codePointCount(0, full.length()))));
        }

        String identity() {
            return LOCAL_CN.equals(catalogID) ? LOCAL_CN + ":" + CardTagIndex.normalizedKey(names[0]) : catalogID;
        }

        boolean isCN() { return LOCAL_CN.equals(catalogID); }

        Member withColor(int value) { return new Member(catalogID, names, value, categoryID); }

        int color() {
            RemoteTagCatalog.Entry entry = RemoteTagCatalog.entryByID(catalogID);
            return entry == null ? color : entry.solidColor == null ? entry.colors[0] : entry.solidColor;
        }

        JSONObject toJson() throws JSONException {
            JSONObject snapshot = new JSONObject();
            RemoteTagCatalog.Entry entry = RemoteTagCatalog.entryByID(catalogID);
            for (int index = 0; index < NAME_KEYS.length; index++)
                snapshot.put(NAME_KEYS[index], entry == null ? names[index] : entry.display(LANGUAGES[index]));
            JSONObject member = new JSONObject().put("catalogID", catalogID).put("names", snapshot)
                    .put("color", CardTagColorPalette.hex(color()));
            if (!SEKAI.equals(categoryID)) member.put("categoryID", categoryID);
            return member;
        }
    }

    private static int sekaiCharacterIndex(String id) {
        if (id == null || !id.matches("tag-[0-9]{4}")) return -1;
        int index = Integer.parseInt(id.substring(4)) - 8;
        return index >= 0 && index < SURNAME_LENGTHS.length ? index : -1;
    }

    private static final class Candidate {
        final RemoteTagCatalog.Entry entry;
        final String categoryID;

        Candidate(RemoteTagCatalog.Entry entry, String categoryID) {
            this.entry = entry;
            this.categoryID = categoryID;
        }
    }

    private static Candidate candidate(String name) {
        RemoteTagCatalog.Entry entry = RemoteTagCatalog.entryFor(name);
        if (entry == null || !"character".equals(entry.kind)) return null;
        for (RemoteTagCatalog.Category category : RemoteTagCatalog.categories()) {
            if ((SEKAI.equals(category.id) && sekaiCharacterIndex(entry.id) >= 0
                    || BANDORI.equals(category.id) || VOCALOID.equals(category.id)
                    || ENSEMBLE.equals(category.id)) && category.contains(entry.id))
                return new Candidate(entry, category.id);
        }
        return null;
    }

    private static boolean allows(String firstID, String firstCategory, String secondID, String secondCategory) {
        if (firstID.equals(secondID)) return false;
        if (firstCategory.equals(secondCategory)) {
            if (SEKAI.equals(firstCategory))
                return sekaiCharacterIndex(firstID) >= 0 && sekaiCharacterIndex(secondID) >= 0;
            return BANDORI.equals(firstCategory) || VOCALOID.equals(firstCategory) || ENSEMBLE.equals(firstCategory);
        }
        return SEKAI.equals(firstCategory) && sekaiCharacterIndex(firstID) >= 0
                && VOCALOID.equals(secondCategory) && VOCALOID_CROSSOVER_IDS.contains(secondID)
                || SEKAI.equals(secondCategory) && sekaiCharacterIndex(secondID) >= 0
                && VOCALOID.equals(firstCategory) && VOCALOID_CROSSOVER_IDS.contains(firstID);
    }

    static boolean hasEligiblePair(List<String> tags) {
        List<Candidate> candidates = new ArrayList<>();
        for (String tag : tags) {
            Candidate candidate = candidate(tag);
            if (candidate == null) continue;
            for (Candidate previous : candidates) {
                if (allows(previous.entry.id, previous.categoryID, candidate.entry.id, candidate.categoryID)) return true;
            }
            candidates.add(candidate);
        }
        return false;
    }

    static TagPair make(String first, String second, String kind) {
        Candidate left = candidate(first), right = candidate(second);
        if ((!CP.equals(kind) && !CB.equals(kind)) || left == null || right == null
                || !allows(left.entry.id, left.categoryID, right.entry.id, right.categoryID)) return null;
        return new TagPair(kind, member(left), member(right));
    }

    static RemoteTagCatalog.Entry dreamCharacter(String source, String target) {
        RemoteTagCatalog.Entry entry = RemoteTagCatalog.entryFor(target);
        if (entry == null || !"character".equals(entry.kind) || RemoteTagCatalog.entryFor(source) != null
                || RemoteTagCatalog.matchesCharacterName(source) || isSensitiveCN(source) || cnKey(source).isEmpty()) return null;
        return entry;
    }

    static String cnKey(String name) {
        String normalized = Normalizer.normalize(name, Normalizer.Form.NFKD).toLowerCase(Locale.ROOT);
        return CN_SEPARATORS.matcher(normalized).replaceAll("");
    }

    static boolean isSensitiveCN(String name) {
        String key = cnKey(name);
        for (String term : SENSITIVE_CN_TERMS) {
            if (key.contains(cnKey(term))) return true;
        }
        return false;
    }

    static TagPair makeDream(String cn, RemoteTagCatalog.Entry character, String kind, int color) {
        if (!CP.equals(kind) && !CB.equals(kind)) return null;
        String[] names = new String[LANGUAGES.length];
        Arrays.fill(names, cn);
        return new TagPair(kind, new Member(LOCAL_CN, names, color, SEKAI), member(new Candidate(character, SEKAI)));
    }

    private static Member member(Candidate candidate) {
        RemoteTagCatalog.Entry entry = candidate.entry;
        String[] names = new String[LANGUAGES.length];
        for (int index = 0; index < names.length; index++) names[index] = entry.display(LANGUAGES[index]);
        return new Member(entry.id, names, entry.solidColor == null ? entry.colors[0] : entry.solidColor, candidate.categoryID);
    }

    boolean isDream() { return left.isCN() || right.isCN(); }
    Member dreamCharacterMember() { return isDream() ? (left.isCN() ? right : left) : null; }
    int cnColor() { return left.isCN() ? left.color() : right.color(); }
    String leftName(String language) { return left.display(language, isDream()); }
    String rightName(String language) { return right.display(language, isDream()); }
    String display(String language) { return leftName(language) + "&" + rightName(language); }
    String identity() { return "pair:" + left.identity() + ":" + right.identity(); }
    int[] colors() { return new int[]{left.color(), right.color()}; }
    boolean isCB() { return CB.equals(kind); }
    TagPair swapped() { return new TagPair(kind, right, left); }
    TagPair withKind(String value) { return new TagPair(CB.equals(value) ? CB : CP, left, right); }
    TagPair withCNColor(int value) {
        return new TagPair(kind, left.isCN() ? left.withColor(value) : left, right.isCN() ? right.withColor(value) : right);
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject().put("kind", kind).put("members", new JSONArray().put(left.toJson()).put(right.toJson()));
    }

    static TagPair fromJson(JSONObject value) {
        if (value == null) return null;
        String kind = value.optString("kind");
        JSONArray members = value.optJSONArray("members");
        if ((!CP.equals(kind) && !CB.equals(kind)) || members == null || members.length() != 2) return null;
        Member[] parsed = new Member[2];
        for (int index = 0; index < 2; index++) {
            JSONObject member = members.optJSONObject(index);
            if (member == null) return null;
            String catalogID = member.optString("catalogID");
            if (!LOCAL_CN.equals(catalogID) && !catalogID.matches("tag-[0-9]{4,}")) return null;
            JSONObject snapshot = member.optJSONObject("names");
            String hex = CardTagColorPalette.normalizedHex(member.optString("color"));
            if (snapshot == null || hex == null) return null;
            String[] names = new String[NAME_KEYS.length];
            for (int locale = 0; locale < names.length; locale++) {
                names[locale] = snapshot.optString(NAME_KEYS[locale]).trim();
                if (names[locale].isEmpty()) return null;
            }
            parsed[index] = new Member(catalogID, names,
                    CardTagColorPalette.parseHex(hex, 0xFF6F7582), member.optString("categoryID", SEKAI));
        }
        boolean leftLocal = LOCAL_CN.equals(parsed[0].catalogID), rightLocal = LOCAL_CN.equals(parsed[1].catalogID);
        if (leftLocal || rightLocal) {
            if (leftLocal == rightLocal) return null;
            RemoteTagCatalog.Entry character = RemoteTagCatalog.entryByID(parsed[leftLocal ? 1 : 0].catalogID);
            return character == null || "character".equals(character.kind) ? new TagPair(kind, parsed[0], parsed[1]) : null;
        }
        return allows(parsed[0].catalogID, parsed[0].categoryID, parsed[1].catalogID, parsed[1].categoryID)
                ? new TagPair(kind, parsed[0], parsed[1]) : null;
    }
}
