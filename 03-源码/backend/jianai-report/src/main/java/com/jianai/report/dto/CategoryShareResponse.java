package com.jianai.report.dto;

import com.jianai.report.domain.ServiceCategoryShare;
import lombok.Data;

import java.io.Serializable;

/** 服务品类营收占比（环形图数据源） */
@Data
public class CategoryShareResponse implements Serializable {

    private Long categoryId;
    private String categoryName;
    private String revenue;
    private int orderCount;
    private double ratio;

    public static CategoryShareResponse from(ServiceCategoryShare s) {
        CategoryShareResponse r = new CategoryShareResponse();
        r.setCategoryId(s.getCategoryId());
        r.setCategoryName(s.getCategoryName());
        r.setRevenue(s.getRevenue().toPlainString());
        r.setOrderCount(s.getOrderCount());
        r.setRatio(s.getRatio());
        return r;
    }
}
