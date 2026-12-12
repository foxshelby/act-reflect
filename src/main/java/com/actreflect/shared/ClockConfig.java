package com.actreflect.shared;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * 系统里所有时间都从注入的 Clock 取，测试才能把"今天"钉住。
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock(AppProperties props) {
        return Clock.system(props.zoneId());
    }
}
