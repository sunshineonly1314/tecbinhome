package com.tecbinai.dto;

import lombok.Data;

import java.util.List;

@Data
public class PurchasePlanResponse {

    private List<PlanItem> plans;
    private String fallbackUrl;

    @Data
    public static class PlanItem {
        private String id;
        private String name;
        private String badge;
        private String price;
        private String priceNote;
        private String description;
        private List<String> features;
        private String purchaseUrl;
        private Boolean highlight;
    }
}
