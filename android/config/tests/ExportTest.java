package com.beicheng.monoconfig;
import java.nio.charset.StandardCharsets;
public class ExportTest {
    public static void main(String[] args) throws Exception {
        String s = new String(System.in.readAllBytes(),StandardCharsets.UTF_8).stripTrailing();
        System.out.write(ProfileExport.encode(s));
        System.out.flush();
    }
}
