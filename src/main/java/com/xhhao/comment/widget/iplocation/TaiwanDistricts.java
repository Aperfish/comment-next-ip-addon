package com.xhhao.comment.widget.iplocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class TaiwanDistricts {
    private record Area(String city, String districts) {}

    private static final List<Area> AREAS = List.of(
        new Area("新北", "板桥 三重 中和 永和 新庄 新店 树林 莺歌 三峡 淡水 汐止 土城 芦洲 五股 泰山 林口 深坑 石碇 坪林 三芝 石门 八里 平溪 双溪 贡寮 金山 万里 乌来 瑞芳"),
        new Area("桃园", "桃园 中坜 平镇 八德 杨梅 芦竹 大溪 龟山 大园 观音 新屋 龙潭 复兴"),
        new Area("台北", "松山 信义 大安 中山 中正 大同 万华 文山 南港 内湖 士林 北投"),
        new Area("台中", "大安 中 西 南 北 东 西屯 南屯 北屯 丰原 东势 大甲 清水 沙鹿 梧栖 后里 神冈 潭子 大雅 新社 石冈 外埔 大肚 龙井 乌日 雾峰 太平 大里 和平"),
        new Area("台南", "东 南 北 中西 安平 安南 永康 归仁 新化 左镇 玉井 楠西 南化 仁德 关庙 龙崎 官田 麻豆 佳里 西港 七股 将军 学甲 北门 新营 后壁 白河 东山 六甲 下营 柳营 盐水 善化 大内 山上 新市 安定"),
        new Area("高雄", "楠梓 左营 鼓山 三民 盐埕 前金 新兴 苓雅 前镇 小港 旗津 凤山 林园 大寮 大树 大社 仁武 鸟松 冈山 桥头 燕巢 田寮 阿莲 路竹 湖内 茄萣 永安 弥陀 梓官 旗山 美浓 六龟 甲仙 杉林 内门 茂林 桃源 那玛夏"),
        new Area("基隆", "中正 七堵 暖暖 仁爱 中山 安乐 信义"),
        new Area("新竹", "东 北 香山"),
        new Area("嘉义", "东 西")
    );

    // Romanized names follow the official bilingual administrative-name table:
    // https://www.freeway.gov.tw/Upload/201709/臺灣地區鄉鎮市區級以上行政區域名稱中英對照表_114442.pdf
    // Keep multiple Chinese names for ambiguous romanizations such as Luzhu and Taoyuan.
    private static final Map<String, Set<String>> ROMANIZED = romanizedNames();

    private static Map<String, Set<String>> romanizedNames() {
        Map<String, Set<String>> names = new HashMap<>();
        String[] groups = {
            "Songshan=松山 Xinyi=信义 Sinyi=信义 Daan=大安 Zhongshan=中山 Zhongzheng=中正 Datong=大同 Wanhua=万华 Wenshan=文山 Nangang=南港 Neihu=内湖 Shilin=士林 Beitou=北投",
            "Banqiao=板桥 Banciao=板桥 Sanchong=三重 Zhonghe=中和 Yonghe=永和 Xinzhuang=新庄 Xindian=新店 Sindian=新店 Shulin=树林 Yingge=莺歌 Sanxia=三峡 Tamsui=淡水 Danshui=淡水 Xizhi=汐止 Tucheng=土城 Luzhou=芦洲 Wugu=五股 Taishan=泰山 Linkou=林口 Shenkeng=深坑 Shiding=石碇 Pinglin=坪林 Sanzhi=三芝 Shimen=石门 Bali=八里 Pingxi=平溪 Shuangxi=双溪 Gongliao=贡寮 Jinshan=金山 Wanli=万里 Wulai=乌来 Ruifang=瑞芳",
            "Taoyuan=桃园,桃源 Zhongli=中坜 Chungli=中坜 Pingzhen=平镇 Bade=八德 Yangmei=杨梅 Luzhu=芦竹,路竹 Daxi=大溪 Guishan=龟山 Dayuan=大园 Guanyin=观音 Xinwu=新屋 Longtan=龙潭 Fuxing=复兴",
            "Central=中 East=东 West=西 South=南 North=北 Xitun=西屯 Nantun=南屯 Beitun=北屯 Fengyuan=丰原 Dongshi=东势 Dajia=大甲 Qingshui=清水 Shalu=沙鹿 Wuqi=梧栖 Houli=后里 Shengang=神冈 Tanzi=潭子 Daya=大雅 Xinshe=新社 Shigang=石冈 Waipu=外埔 Dadu=大肚 Longjing=龙井 Wuri=乌日 Wufeng=雾峰 Taiping=太平 Dali=大里 Heping=和平",
            "WestCentral=中西 Anping=安平 Annan=安南 Yongkang=永康 Guiren=归仁 Xinhua=新化 Zuozhen=左镇 Yujing=玉井 Nanxi=楠西 Nanhua=南化 Rende=仁德 Guanmiao=关庙 Longqi=龙崎 Guantian=官田 Madou=麻豆 Jiali=佳里 Xigang=西港 Qigu=七股 Jiangjun=将军 Xuejia=学甲 Beimen=北门 Xinying=新营 Houbi=后壁 Baihe=白河 Dongshan=东山 Liujia=六甲 Xiaying=下营 Liuying=柳营 Yanshui=盐水 Shanhua=善化 Danei=大内 Shanshang=山上 Xinshi=新市 Anding=安定",
            "Nanzi=楠梓 Zuoying=左营 Gushan=鼓山 Sanmin=三民 Yancheng=盐埕 Qianjin=前金 Xinxing=新兴 Lingya=苓雅 Qianzhen=前镇 Xiaogang=小港 Qijin=旗津 Fengshan=凤山 Linyuan=林园 Daliao=大寮 Dashu=大树 Dashe=大社 Renwu=仁武 Niaosong=鸟松 Gangshan=冈山 Qiaotou=桥头 Yanchao=燕巢 Tianliao=田寮 Alian=阿莲 Hunei=湖内 Qieding=茄萣 Yongan=永安 Mituo=弥陀 Ziguan=梓官 Qishan=旗山 Meinong=美浓 Liugui=六龟 Jiaxian=甲仙 Shanlin=杉林 Neimen=内门 Maolin=茂林 Namaxia=那玛夏",
            "Qidu=七堵 Nuannuan=暖暖 Renai=仁爱 Anle=安乐 Xiangshan=香山"
        };
        for (String group : groups) {
            for (String item : group.split(" ")) {
                String[] pair = item.split("=", 2);
                names.put(pair[0].toLowerCase(Locale.ROOT), Set.of(pair[1].split(",")));
            }
        }
        return Map.copyOf(names);
    }

    private record Match(String city, String district) {
        String display() {
            return "台湾·" + city + "·" + district + "区";
        }
    }

    static String location(String city, String region) {
        String name = simplified(city).strip();
        boolean englishDistrict = name.matches("(?i).*\\s+(District|Dist\\.?)$");
        boolean explicitDistrict = name.endsWith("区") || englishDistrict;
        String district = name.replaceFirst("区$", "")
            .replaceFirst("(?i)\\s+(District|Dist\\.?)$", "");
        if (district.isEmpty()) return "";
        String key = district.toLowerCase(Locale.ROOT).replaceAll("[\\s'’\\-]", "");
        Set<String> districtNames = ROMANIZED.getOrDefault(key, Set.of(district));
        // A bare Taoyuan or a bare directional name is not sufficient district evidence.
        if (!explicitDistrict && (district.equals("桃园") || district.equalsIgnoreCase("Taoyuan")
            || districtNames.stream().anyMatch(value -> value.length() == 1))) return "";

        List<Match> candidates = new ArrayList<>();
        for (Area area : AREAS) {
            for (String known : area.districts().split(" ")) {
                if (districtNames.contains(known)) candidates.add(new Match(area.city(), known));
            }
        }
        if (candidates.size() == 1) return candidates.getFirst().display();
        String regionCity = SplitIpEngine.admin(SplitIpNames.local("台湾", simplified(region), false));
        return candidates.stream().filter(match -> match.city().equals(regionCity))
            .findFirst().map(Match::display).orElse("");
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
