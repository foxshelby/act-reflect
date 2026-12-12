package com.actreflect;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ActReflectApplication {

    public static void main(String[] args) throws IOException {
        // 与 application.yml 里 jdbc:sqlite:./data/... 保持一致：库文件所在目录必须先存在
        Files.createDirectories(Path.of("data"));
        SpringApplication.run(ActReflectApplication.class, args);
    }
}
