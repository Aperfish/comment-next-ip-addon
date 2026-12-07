package io.github.commentipaddon.internal.widget.iplocation;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import com.fasterxml.jackson.databind.ObjectMapper;
public class DistrictTest {
    static int n;
    static void eq(Object expected,Object actual){n++;if(!Objects.equals(expected,actual))throw new AssertionError(expected+" != "+actual);}
    static String baidu(String p,String c,String d){return "{\"status\":0,\"content\":{\"address_detail\":{\"province\":\""+p+"\",\"city\":\""+c+"\",\"district\":\""+d+"\"}}}";}
    public static void main(String[] args)throws Exception {
        String json=baidu("广东省","深圳市","南山区");
        eq("广东·深圳·南山区",SplitIpEngine.parse(json,true));
        eq("广东·深圳",SplitIpEngine.parse(json,false));
        eq("吉林·吉林·船营区",SplitIpEngine.parse(baidu("吉林省","吉林市","船营区"),true));
        eq("吉林·吉林",SplitIpEngine.parse(baidu("吉林省","吉林市","船营区"),false));
        for(String city:List.of("北京","上海","天津","重庆"))for(boolean on:List.of(true,false))eq(on ? city+"·测试区" : city,SplitIpEngine.parse(baidu(city+"市",city+"市","测试区"),on));
        for(String district:List.of("","0","unknown","440305","市辖区"))eq("广东·深圳",SplitIpEngine.parse(baidu("广东省","深圳市",district),true));
        eq("广东·深圳",SplitIpEngine.parse(baidu("广东省","深圳市","深圳市"),true));
        eq("四川·成都·新津区",SplitIpEngine.parse("{\"data\":{\"country\":\"中国\",\"prov\":\"四川省\",\"city\":\"成都市\",\"county\":\"新津区\"}}",true));
        eq("美国·俄亥俄州·哥伦布",SplitIpEngine.parse("{\"countryCode\":\"US\",\"regionName\":\"Ohio\",\"city\":\"Columbus\",\"district\":\"foo\"}",true));
        eq("台湾·台北·中山区",SplitIpEngine.parse("{\"countryCode\":\"TW\",\"city\":\"台北市\",\"district\":\"中山区\"}",true));
        eq("",SplitIpEngine.parse("{\"status\":1}",true));
        eq("台湾·台北",SplitIpEngine.parse("{\"countryCode\":\"TW\",\"city\":\"台北市\",\"district\":\"中山区\"}",false));
        eq("台湾·台北",SplitIpEngine.parse("{\"countryCode\":\"TW\",\"city\":\"台北市\"}",true));
        String banqiao = "{\"countryCode\":\"TW\",\"regionName\":\"臺北市\",\"city\":\"板橋\",\"district\":\"\"}";
        eq("台湾·新北·板桥区", SplitIpEngine.parse(banqiao, true));
        eq("台湾·板橋", SplitIpEngine.parse(banqiao, false));
        eq("台湾·新北·莺歌区", SplitIpEngine.parse(banqiao.replace("板橋", "鶯歌"), true));
        eq("台湾·桃园·中坜区", SplitIpEngine.parse(banqiao.replace("板橋", "中壢區"), true));
        eq("台湾·中山", SplitIpEngine.parse(banqiao.replace("板橋", "中山").replace("臺北市", ""), true));
        eq("台湾·基隆·中山区", SplitIpEngine.parse(banqiao.replace("板橋", "中山").replace("臺北市", "基隆市"), true));
        String preserved=CommentNextIpLocationResponseParser.location(new ObjectMapper().readTree(json));
        eq(true,preserved.contains("南山区"));
        eq("广东·深圳·南山区",SplitIpEngine.parse(preserved,true));
        var on=new SplitIpEngine.Options(true,"https://domestic/{ip}","https://foreign/{ip}",1440,500,true,true);
        var off=new SplitIpEngine.Options(true,"https://domestic/{ip}","https://foreign/{ip}",1440,500,true,false);
        eq(false,on.equals(off));
        var engine=new SplitIpEngine(ip->"中国|广东省|深圳市|0|CN");AtomicInteger requests=new AtomicInteger();
        for(var option:List.of(off,on,off,on)) {
            String expected=option.domesticDistrictEnabled()?"广东·深圳·南山区":"广东·深圳";
            eq(expected,engine.resolve("223.5.5.5",option,(a,b,c)->{requests.incrementAndGet();return SplitIpEngine.parse(json,option.domesticDistrictEnabled());}));
        }
        for (String region : List.of("中国|台湾省|0|ISP|CN", "中國|0|臺灣省|0|ISP", "Taiwan|0|0|ISP|TW")) {
            var taiwan = new SplitIpEngine(ip -> region);
            String found = taiwan.resolve("8.8.4.4", on, (ip, template, timeout) -> {
                eq(on.foreign(), template);
                return SplitIpEngine.parse("""
                    {"status":"success","countryCode":"TW","regionName":"新北市","city":"新店","district":""}
                    """, on.domesticDistrictEnabled());
            });
            eq("台湾·新北·新店区", found);
            eq("台湾", SplitIpEngine.offline(region.split("\\|", -1)));
        }
        eq(2,requests.get());
        eq("广东·深圳",new SplitIpEngine(ip->"中国|广东省|深圳市|0|CN").resolve("223.5.5.5",on,(a,b,c)->""));
        // DB-IP v2 free response and paid response fixtures, verified through the packaged parser.
        String dbIp = """
            {"ipAddress":"8.8.8.8","countryCode":"US","countryName":"United States",
             "stateProvCode":"CA","stateProv":"California","city":"Mountain View"}
            """;
        eq("美国·加利福尼亚州·山景城", SplitIpEngine.parse(dbIp, false));
        eq("美国·加利福尼亚州·山景城", SplitIpEngine.parse(dbIp, true));
        String unknownNames = SplitIpEngine.parse("""
            {"countryCode":"FR","countryName":"France","stateProv":"Île-de-France","city":"Nanterre"}
            """, true);
        eq("法国·Île-de-France·Nanterre", unknownNames);
        var translationCache = new SplitIpTranslationCache();
        eq("法国·法兰西岛·楠泰尔", translationCache.translate(unknownNames, "dbip-fixture", text -> {
            eq("法国·Île-de-France·Nanterre", text);
            return "法国·法兰西岛·楠泰尔";
        }));
        eq("法国·Île-de-France·Nanterre", translationCache.translate(unknownNames, "dbip-failure", text -> ""));
        eq("United States·California·Mountain View", SplitIpEngine.parse(dbIp.replace("\"countryCode\":\"US\",", ""), false));
        eq("台湾·新北·板桥区", SplitIpEngine.parse("""
            {"countryCode":"TW","countryName":"Taiwan","stateProv":"Taipei","city":"Banqiao District"}
            """, true));
        eq("台湾·新北·莺歌区", SplitIpEngine.parse("""
            {"countryCode":"TW","countryName":"Taiwan","stateProv":"Taipei","city":"Yingge District"}
            """, true));
        eq("台湾·桃园·中坜区", SplitIpEngine.parse("""
            {"countryCode":"TW","countryName":"Taiwan","stateProv":"Taoyuan","city":"Zhongli District"}
            """, true));
        eq("台湾·台北", SplitIpEngine.parse("""
            {"countryCode":"TW","countryName":"Taiwan","stateProv":"Taiwan","city":"Taipei"}
            """, true));
        eq("台湾·高雄", SplitIpEngine.parse("""
            {"countryCode":"TW","countryName":"Taiwan","stateProv":"Kaohsiung","city":"Kaohsiung City"}
            """, true));
        eq("台湾·新北·新店区", SplitIpEngine.parse("""
            {"countryCode":"TW","countryName":"Taiwan","stateProv":"New Taipei City",
             "city":"New Taipei City","district":"Xindian District"}
            """, true));
        eq("台湾·新北", SplitIpEngine.parse("""
            {"countryCode":"TW","countryName":"Taiwan","stateProv":"New Taipei City",
             "city":"New Taipei City","district":"Xindian District"}
            """, false));
        eq("台湾·Zhongshan District", SplitIpEngine.parse("""
            {"countryCode":"TW","countryName":"Taiwan","stateProv":"Taiwan","city":"Zhongshan District"}
            """, true));
        eq("", SplitIpEngine.parse("{\"errorCode\":\"INVALID_ADDRESS\",\"error\":\"invalid address\"}", true));
        var dbIpOptions = new SplitIpEngine.Options(true, on.domestic(), "https://api.db-ip.com/v2/free/{ip}",1440,3000,true,true);
        var dbIpEngine = new SplitIpEngine(ip -> "中国|台湾省|0|ISP|CN");
        eq("台湾·新北·板桥区", dbIpEngine.resolve("2001:4860:4860::8888", dbIpOptions, (ip, template, timeout) -> {
            eq("https://api.db-ip.com/v2/free/2001:4860:4860::8888", SplitIpEngine.uri(ip, template).toString());
            return SplitIpEngine.parse("""
                {"countryCode":"TW","countryName":"Taiwan","stateProv":"Taipei","city":"Banqiao District"}
                """, dbIpOptions.domesticDistrictEnabled());
        }));
        eq("台湾·桃园", SplitIpEngine.parse("""
            {"countryCode":"TW","countryName":"Taiwan","stateProv":"Taiwan","city":"Taoyuan"}
            """, true));
        eq("台湾·桃园·芦竹区", SplitIpEngine.parse("""
            {"countryCode":"TW","countryName":"Taiwan","stateProv":"Taoyuan","city":"Luzhu District"}
            """, true));
        eq("台湾·高雄·路竹区", SplitIpEngine.parse("""
            {"countryCode":"TW","countryName":"Taiwan","stateProv":"Kaohsiung City","city":"Luzhu District"}
            """, true));
        eq("台湾·Luzhu District", SplitIpEngine.parse("""
            {"countryCode":"TW","countryName":"Taiwan","stateProv":"Taiwan","city":"Luzhu District"}
            """, true));
        eq("台湾·Banqiao District", SplitIpEngine.parse("""
            {"countryCode":"TW","countryName":"Taiwan","stateProv":"Taipei","city":"Banqiao District"}
            """, false));
        eq("美国·加利福尼亚州·山景城",
            new SplitIpEngine(ip -> "美国|California|Mountain View|ISP|US").resolve(
                "8.8.8.8", dbIpOptions, (ip, template, timeout) ->
                    SplitIpEngine.parse("{\"errorCode\":\"QUOTA_EXCEEDED\",\"error\":\"Quota exceeded\"}")));
        System.out.println("PASS "+n+" district assertions against final addon JAR; includes preserved API fields, switch/cache isolation, municipalities, fallback and overseas regressions.");
    }
}
