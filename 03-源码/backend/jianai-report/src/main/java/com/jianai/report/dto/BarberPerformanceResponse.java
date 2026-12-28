package com.jianai.report.dto;

import com.jianai.report.domain.BarberPerformance;
import lombok.Data;

import java.io.Serializable;

/**
 * 技师业绩行（FR-20 排行接口返回体）。
 *
 * <p>实现 {@link Serializable} 是为了能整体进 Redis——缓存的是
 * <b>JSON 字符串</b>，Jackson 反序列化时需要类型信息，但本类是纯 DTO，
 * 无需 Java 序列化；这里标记仅为语义显式（框架不会用到它）。
 */
@Data
public class BarberPerformanceResponse implements Serializable {

    private Long barberId;
    private String barberName;
    private String revenue;
    private int orderCount;
    private String avgPrice;
    private int noShowCount;

    public static BarberPerformanceResponse from(BarberPerformance p) {
        BarberPerformanceResponse r = new BarberPerformanceResponse();
        r.setBarberId(p.getBarberId());
        r.setBarberName(p.getBarberName());
        r.setRevenue(p.getRevenue().toPlainString());
        r.setOrderCount(p.getOrderCount());
        r.setAvgPrice(p.getAvgPrice().toPlainString());
        r.setNoShowCount(p.getNoShowCount());
        return r;
    }
}
