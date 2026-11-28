package com.example.orderservice.vo;

import lombok.Data;

import java.util.Date;

@Data
public class ResponseCatalog {
    private String productId;
    private Integer qty;
    private Integer unitPrice;
    private Integer totalPrice;
    private Date createdAt;
    private String productName; // 추가
    private Integer stock; // 추가
}