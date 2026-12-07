package io.github.commentipaddon;

import java.util.Map;

public final class VisitorResponseTest {
    public static void main(String[] args) {
        for (String place : new String[] {"吉林·吉林", "北京·海淀区", "台湾·新北·板桥区", "美国·加利福尼亚州·山景城"}) {
            var response = VisitorLocationEndpoint.responseBody(place);
            if (!response.equals(Map.of("status", "success", "location", place, "country", place))) {
                throw new AssertionError("Visitor response changed the resolved format");
            }
        }
        if (!VisitorLocationEndpoint.responseBody("").equals(Map.of("status", "fail", "location", "", "country", ""))) {
            throw new AssertionError("Unknown/disabled visitor response mismatch");
        }
        System.out.println("PASS visitor response format and limited response fields.");
    }
}
