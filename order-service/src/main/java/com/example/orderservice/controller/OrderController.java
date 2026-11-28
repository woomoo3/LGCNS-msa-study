package com.example.orderservice.controller;

import com.example.orderservice.client.CatalogServiceClient;
import com.example.orderservice.dto.OrderDto;
import com.example.orderservice.jpa.OrderEntity;
import com.example.orderservice.kafka.OrderProducer;
import com.example.orderservice.service.OrderService;
import com.example.orderservice.vo.RequestOrder;
import com.example.orderservice.vo.ResponseCatalog;
import com.example.orderservice.vo.ResponseOrder;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@RestController
@RequestMapping("/order-service")
@Slf4j
public class OrderController {
    Environment env;
    OrderService orderService;
    OrderProducer orderProducer;
    CatalogServiceClient catalogServiceClient; // FeignClient 선언


    @Autowired
    public OrderController(Environment env,
                           OrderService orderService,
                           OrderProducer orderProducer,
                           CatalogServiceClient catalogServiceClient) {
        this.env = env;
        this.orderService = orderService;
        this.orderProducer = orderProducer;
        this.catalogServiceClient = catalogServiceClient;
    }

    @GetMapping("/health-check")
    public String status() {
        return String.format("It's Working in Order Service on LOCAL PORT %s (SERVER PORT %s)",
                env.getProperty("local.server.port"),
                env.getProperty("server.port"));
    }

    @PostMapping("/{userId}/orders")
    public ResponseEntity<ResponseOrder> createOrder(@PathVariable("userId") String userId,
                                                     @RequestBody RequestOrder orderDetails) {
        log.info("Before add orders data");
        ModelMapper mapper = new ModelMapper();
        mapper.getConfiguration().setMatchingStrategy(MatchingStrategies.STRICT);

        OrderDto orderDto = mapper.map(orderDetails, OrderDto.class);
        orderDto.setUserId(userId);
        /* jpa */
        OrderDto createdOrder = orderService.createOrder(orderDto);
        ResponseOrder responseOrder = mapper.map(createdOrder, ResponseOrder.class);

        /* Send this order to the Kafka */
        orderProducer.send("example-catalog-topic", orderDto);

        log.info("After added orders data");
        return ResponseEntity.status(HttpStatus.CREATED).body(responseOrder);
    }

    @GetMapping("/{userId}/orders")
    public ResponseEntity<List<ResponseOrder>> getOrder(@PathVariable("userId") String userId) throws Exception {
        log.info("Before retrieve orders data");
        Iterable<OrderEntity> orderList = orderService.getOrdersByUserId(userId);

        List<ResponseOrder> result = new ArrayList<>();
        orderList.forEach(v -> {
//            result.add(new ModelMapper().map(v, ResponseOrder.class));

            // Feign Client 통신 로직 추가
            ResponseOrder responseOrder = new ModelMapper().map(v, ResponseOrder.class);

            try {
                // 카탈로그 서비스 호출
                ResponseCatalog catalog = catalogServiceClient.getCatalog(v.getProductId());
                responseOrder.setProductName(catalog.getProductName());
            } catch (Exception e) {
                log.error("Catalog Service 호출 에러: {}", e.getMessage());
            }

            result.add(responseOrder);
        });

        /* 타임 리미터 4초가 동작하는지 테스트 */
//        try {
//            Random rnd = new Random();
//            int value = rnd.nextInt(5);
//            if (value % 2 == 0) {
//                Thread.sleep(10000);
//                throw new Exception("장애 발생 - Timeout");
//            }
//        } catch (InterruptedException e) {
//            log.warn(e.getMessage());
//        }

        /* 분산 추적해서 오류가 발생했을 때 테스트 */
//        try {
//            Thread.sleep(10000);
//            throw new Exception("장애 발생 - Timeout");
//        } catch (InterruptedException e) {
//            log.warn(e.getMessage());
//        }

        log.info("Add retrieved orders data");

        return ResponseEntity.status(HttpStatus.OK).body(result);
    }
}