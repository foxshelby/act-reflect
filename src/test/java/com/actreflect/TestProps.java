package com.actreflect;

import org.springframework.test.context.DynamicPropertyRegistry;

import java.nio.file.Path;
import java.util.UUID;

/**
 * 所有测试共用一个临时 SQLite 文件（同一个 JVM 内路径固定），
 * 这样 Spring 上下文只建一次，也避免内存库跨连接不可见的问题。
 */
public final class TestProps {

    public static final String DB_URL = "jdbc:sqlite:" + Path.of(
                    System.getProperty("java.io.tmpdir"),
                    "act-reflect-test-" + UUID.randomUUID() + ".db")
            .toString().replace('\\', '/');

    private TestProps() {
    }

    public static void apply(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> DB_URL);
        registry.add("spring.datasource.hikari.maximum-pool-size", () -> 1);
    }
}
