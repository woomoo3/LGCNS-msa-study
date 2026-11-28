package com.example.catalogservice.dto;

import lombok.Data;

@Data
public class CatalogDto { // implements Serializable {
    private String productId;
    private Integer qty;
    private Integer unitPrice;
    private Integer totalPrice;
    private String productName; // 추가: 상품 이름
    private Integer stock; // 추가: 재고 수량

    private String orderId;
    private String userId;
}
