package com.example.orderservice.client;

import com.example.orderservice.vo.ResponseCatalog;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

// 유레카에 등록된 카탈로그 서비스의 이름
@FeignClient(name = "CATALOG-SERVICE")
public interface CatalogServiceClient {

    // GET http://localhost:8000/catalog-service/catalogs/CATALOG-001
    @GetMapping("/catalog-service/catalogs/{productId}")
    ResponseCatalog getCatalog(@PathVariable("productId") String productId);
}