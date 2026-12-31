package com.beicheng.monoconfig;

import java.nio.charset.StandardCharsets;

final class ProfileExport {
    private ProfileExport() {}
    static byte[] encode(String json) {
        // Android JSON escapes slashes. The module parses this file with go-yaml.
        return (json.replace("\\/", "/") + "\n").getBytes(StandardCharsets.UTF_8);
    }
}
