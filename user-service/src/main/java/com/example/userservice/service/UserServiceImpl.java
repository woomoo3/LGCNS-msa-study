package com.example.userservice.service;

import com.example.userservice.client.OrderServiceClient;
import com.example.userservice.dto.UserDto;
import com.example.userservice.jpa.UserEntity;
import com.example.userservice.jpa.UserRepository;
import com.example.userservice.vo.ResponseOrder;
import feign.FeignException;
import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.decorators.Decorators;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.retry.Retry;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

@Service
@Slf4j
public class UserServiceImpl implements UserService {
    Environment env;

    UserRepository userRepository;

    BCryptPasswordEncoder passwordEncoder;

    RestTemplate restTemplate;

    OrderServiceClient orderServiceClient;

    CircuitBreakerFactory circuitBreakerFactory;

    RateLimiter customRateLimiter;
    Bulkhead    customBulkhead;
    Retry       customRetry;

    public UserServiceImpl(Environment env,
                           UserRepository userRepository,
                           BCryptPasswordEncoder passwordEncoder,
                           RestTemplate restTemplate,
                           OrderServiceClient orderServiceClient,
                           CircuitBreakerFactory circuitBreakerFactory,
                           RateLimiter customRateLimiter,
                           Bulkhead customBulkhead,
                           Retry customRetry) {
        this.env = env;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.restTemplate = restTemplate;
        this.orderServiceClient = orderServiceClient;
        this.circuitBreakerFactory = circuitBreakerFactory;
        this.customRateLimiter = customRateLimiter;
        this.customBulkhead = customBulkhead;
        this.customRetry = customRetry;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        UserEntity userEntity = userRepository.findByEmail(username);

        if (userEntity == null)
            throw new UsernameNotFoundException(username + ": not found");

        return new User(userEntity.getEmail(), userEntity.getEncryptedPwd(),
                true, true, true, true,
                new ArrayList<>());
    }

    @Override
    public UserDto createUser(UserDto userDto) {
        userDto.setUserId(UUID.randomUUID().toString());

        ModelMapper mapper = new ModelMapper();
        mapper.getConfiguration().setMatchingStrategy(MatchingStrategies.STRICT);
        UserEntity userEntity = mapper.map(userDto, UserEntity.class);
//        userEntity.setEncryptedPwd("encrypted_password");
        userEntity.setEncryptedPwd(passwordEncoder.encode(userDto.getPwd()));

        userRepository.save(userEntity);

        UserDto returnUserDto = mapper.map(userEntity, UserDto.class);

        return returnUserDto;
    }

    @Override
    public UserDto getUserByUserId(String userId) {
        UserEntity userEntity = userRepository.findByUserId(userId);

        if (userEntity == null)
            throw new UsernameNotFoundException("User not found");

        UserDto userDto = new ModelMapper().map(userEntity, UserDto.class);

//        초기에 임시로 빈 리스트 저장
//        List<ResponseOrder> orderList = new ArrayList<>();

        /* using a rest  template */
        // 주문 서비스와 통신 - 사용자의 주문 내역 조회
//        String orderUrl = String.format(env.getProperty("order-service.url"), userId);
//        ResponseEntity<List<ResponseOrder>> orderListResponse =
//                restTemplate.exchange(orderUrl, HttpMethod.GET, null,
//                    new ParameterizedTypeReference<List<ResponseOrder>>() {
//                });
//        List<ResponseOrder> orderList = orderListResponse.getBody();// 실제 주문 내역

        /* using a open feign */
//        List<ResponseOrder> orderList = orderServiceClient.getOrders(userId);

//        /* feign error handling */
//        List<ResponseOrder> orderList = null;
//        try {
//            orderList = orderServiceClient.getOrders(userId);
//        } catch (FeignException e) {
//            log.error(e.getMessage());
//        }

//        /* ErrorDecoder */
//        List<ResponseOrder> orderList = orderServiceClient.getOrders(userId);

        /* CircuitBreaker */
        log.info("Before call orders microservice");
        CircuitBreaker circuitBreaker = circuitBreakerFactory.create("circuitbreaker");

//        List<ResponseOrder> orderList = circuitBreaker.run(() -> orderServiceClient.getOrders(userId),
//                throwable -> {
//                    log.warn("fallback 실행 {}", throwable.getClass().getSimpleName());
//                    return new ArrayList<>();
//                }); // 문제 발생 시 빈 리스트 반환

        // RateLimiter, BulkHead, Retry customizing
        // 핵심 로직을 Supplier로 감싼다
        Supplier<List<ResponseOrder>> orderSupplier = () -> orderServiceClient.getOrders(userId);

        // Decorators를 사용해 기능들을 감싼다
        Supplier<List<ResponseOrder>> decoratedSupplier = Decorators.ofSupplier(orderSupplier)
                .withRateLimiter(customRateLimiter) // 1번 방어막: 처리율 제한
                .withBulkhead(customBulkhead)   // 2번 방어막: 동시성 제한
                .withRetry(customRetry)         // 3번 방어막: 실패 시 재시도
                .decorate();

        // 기존처럼 circuitBreaker.run() 안에 넣되, 실행할 함수로 decoratedSupplier::get 을 넘긴다.
                List<ResponseOrder> orderList = circuitBreaker.run(decoratedSupplier::get,
                throwable -> {
                    log.warn("fallback 실행: {}", throwable.getClass().getSimpleName());
                    log.warn("에러 메시지: {}", throwable.getMessage());
                    return new ArrayList<>();
                }); // 어떤 문제(재시도 실패, 속도초과, 동시성초과 등)가 발생하든 여기서 빈 리스트를 반환

        userDto.setOrders(orderList);
        log.info("After call orders microservice");

        return userDto;
    }

    @Override
    public Iterable<UserEntity> getUserByAll() {
        return userRepository.findAll();
    }

    @Override
    public UserDto getUserDetailsByEmail(String email) {
        UserEntity userEntity = userRepository.findByEmail(email);
        if (userEntity == null)
            throw new UsernameNotFoundException(email);

        ModelMapper mapper = new ModelMapper();
        mapper.getConfiguration().setMatchingStrategy(MatchingStrategies.STRICT);

        UserDto userDto = mapper.map(userEntity, UserDto.class);
        return userDto;
    }
}
