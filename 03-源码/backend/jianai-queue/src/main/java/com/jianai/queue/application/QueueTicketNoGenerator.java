package com.jianai.queue.application;

import org.springframework.stereotype.Component;

/**
 * 排队票号生成器。
 *
 * <p>票号格式：<b>字母 + 3 位序号</b>，如 {@code A012}。
 * <ul>
 *   <li>前缀字母按<b>技师分组</b>（不同技师用不同字母，顾客一眼分辨该去哪位技师处）</li>
 *   <li>数字为该技师当日队列序号，从 1 递增</li>
 * </ul>
 *
 * <p><b>为什么不全局自增：</b>全局单号（如 001、002…）会让顾客搞不清
 * 「前面还有几位」—— 因为前面的人可能属于别的技师。按技师分组后，
 * 顾客只看自己技师的字母队列即可。
 *
 * <p>字母用 {@code (barberId-1) % 26} 映射到 A~Z；超过 26 位技师时循环复用字母，
 * 但序号仍唯一，仅前缀可能重复（演示规模下不会发生）。
 */
@Component
public class QueueTicketNoGenerator {

    private static final char BASE = 'A';

    /** 按技师生成前缀字母 */
    public String prefixForBarber(Long barberId) {
        int idx = (int) ((barberId == null ? 1 : barberId - 1) % 26);
        return String.valueOf((char) (BASE + idx));
    }

    /** 组合成完整票号：前缀 + 3 位零填充序号 */
    public String generate(String prefix, int seqNo) {
        return prefix + String.format("%03d", seqNo);
    }
}
