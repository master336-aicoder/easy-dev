package com.lc.common.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 业务编号生成器：前缀 + yyyyMMdd + 6 位序列 + 3 位随机，单机唯一。
 * 集群环境需替换为 Redis 自增或号段模式，接口保持不变。
 */
public final class CodeGenerator {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final AtomicLong SEQ = new AtomicLong(0);
    private static final long MAX_SEQ = 999_999L;

    private CodeGenerator() {
    }

    public static String next(String prefix) {
        long seq = SEQ.updateAndGet(v -> v >= MAX_SEQ ? 1 : v + 1);
        int rnd = ThreadLocalRandom.current().nextInt(1000);
        return prefix + LocalDateTime.now().format(DAY) + String.format("%06d%03d", seq, rnd);
    }
}