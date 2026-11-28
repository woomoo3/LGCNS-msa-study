package com.example.catalogservice.controller;

import com.example.catalogservice.jpa.CatalogEntity;
import com.example.catalogservice.service.CatalogService;
import com.example.catalogservice.vo.ResponseCatalog;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/catalog-service")
public class CatalogController {
    Environment env;
    CatalogService catalogService;

    @Autowired
    private DiscoveryClient discoveryClient;

    @Autowired
    public CatalogController(Environment env, CatalogService catalogService) {
        this.env = env;
        this.catalogService = catalogService;
    }

    @GetMapping("/health-check")
    public String status() {
        return String.format("It's Working in Catalog Service on LOCAL PORT %s (SERVER PORT %s)",
                env.getProperty("local.server.port"),
                env.getProperty("server.port"));
    }

    @GetMapping("/catalogs")
    public ResponseEntity<List<ResponseCatalog>> getCatalogs() {
        Iterable<CatalogEntity> catalogList = catalogService.getAllCatalogs();

        List<ResponseCatalog> result = new ArrayList<>();
        catalogList.forEach(v -> {
            result.add(new ModelMapper().map(v, ResponseCatalog.class));
        });


        return ResponseEntity.status(HttpStatus.OK).body(result);
    }

    // 추가
    @GetMapping("/catalogs/{productId}")
    public ResponseEntity<ResponseCatalog> getCatalog(@PathVariable("productId") String productId) {

        // Service를 통해 DB에서 해당 productId를 가진 상품을 찾아옴
        CatalogEntity catalogEntity = catalogService.getCatalogByProductId(productId);

        // 만약 상품이 없다면 404 Not Found 반환
        if(catalogEntity == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }

        //ModelMapper로 Entity -> Response 객체로 변환
        ResponseCatalog responseCatalog = new ModelMapper().map(catalogEntity, ResponseCatalog.class);

        //상태코드 200(OK)와 함께 데이터 반환
        return ResponseEntity.status(HttpStatus.OK).body(responseCatalog);
    }
}
