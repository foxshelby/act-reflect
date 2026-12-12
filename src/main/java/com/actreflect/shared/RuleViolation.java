package com.actreflect.shared;

/**
 * 用户做了系统不允许的组合时抛出。消息直接给用户看，要写人话，不要写字段名。
 */
public class RuleViolation extends RuntimeException {

    public RuleViolation(String message) {
        super(message);
    }
}
