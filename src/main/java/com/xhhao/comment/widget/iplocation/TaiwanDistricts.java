package com.xhhao.comment.widget.iplocation;

import java.util.List;

final class TaiwanDistricts {
    private record Area(String city, String districts) {}

    private static final List<Area> AREAS = List.of(
        new Area("新北", "板桥 三重 中和 永和 新庄 新店 树林 莺歌 三峡 淡水 汐止 土城 芦洲 五股 泰山 林口 深坑 石碇 坪林 三芝 石门 八里 平溪 双溪 贡寮 金山 万里 乌来 瑞芳"),
        new Area("桃园", "中坜 平镇 八德 杨梅 芦竹 大溪 龟山 大园 观音 新屋 龙潭 复兴"),
        new Area("台北", "松山 信义 大安 中山 中正 大同 万华 文山 南港 内湖 士林 北投"),
        new Area("台中", "大安 中 西 南 北 东 西屯 南屯 北屯 丰原 东势 大甲 清水 沙鹿 梧栖 后里 神冈 潭子 大雅 新社 石冈 外埔 大肚 龙井 乌日 雾峰 太平 大里 和平"),
        new Area("台南", "中西 安平 安南 永康 归仁 新化 左镇 玉井 楠西 南化 仁德 关庙 龙崎 官田 麻豆 佳里 西港 七股 将军 学甲 北门 新营 后壁 白河 东山 六甲 下营 柳营 盐水 善化 大内 山上 新市 安定"),
        new Area("高雄", "楠梓 左营 鼓山 三民 盐埕 前金 新兴 苓雅 前镇 小港 旗津 凤山 林园 大寮 大树 大社 仁武 鸟松 冈山 桥头 燕巢 田寮 阿莲 路竹 湖内 茄萣 永安 弥陀 梓官 旗山 美浓 六龟 甲仙 杉林 内门 茂林 桃源 那玛夏"),
        new Area("基隆", "中正 七堵 暖暖 仁爱 中山 安乐 信义"),
        new Area("新竹", "东 北 香山"),
        new Area("嘉义", "东 西")
    );

    static String location(String city, String region) {
        String district = simplified(city).replaceFirst("区$", "");
        // One-character names are too broad to infer a district without an explicit suffix.
        if (district.isEmpty() || (district.length() == 1 && !simplified(city).endsWith("区"))) return "";
        var candidates = AREAS.stream()
            .filter(area -> List.of(area.districts().split(" ")).contains(district))
            .toList();
        if (candidates.size() == 1) return display(candidates.getFirst(), district);
        String regionCity = SplitIpEngine.admin(SplitIpNames.local("台湾", simplified(region), false));
        return candidates.stream().filter(area -> area.city().equals(regionCity))
            .findFirst().map(area -> display(area, district)).orElse("");
    }

    private static String display(Area area, String district) {
        return "台湾·" + area.city() + "·" + district + "区";
    }

    private static String simplified(String value) {
        String traditional = "臺橋鶯壢區園樹峽蘆雙貢烏萬楊龜觀龍復興義華內豐東勢梧棲後岡霧歸鎮關廟將軍學營鹽善鹽埕鹽鳳鳥橋燕蓮彌濃龜瑪愛樂";
        String simplified  = "台桥莺坜区园树峡芦双贡乌万杨龟观龙复兴义华内丰东势梧栖后冈雾归镇关庙将军学营盐善盐埕盐凤鸟桥燕莲弥浓龟玛爱乐";
        StringBuilder result = new StringBuilder(value.length());
        for (char character : value.toCharArray()) {
            int index = traditional.indexOf(character);
            result.append(index < 0 ? character : simplified.charAt(index));
        }
        return result.toString();
    }
}
