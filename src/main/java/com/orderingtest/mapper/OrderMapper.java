package com.orderingtest.mapper;

import com.orderingtest.entity.OrderEntity;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;

@Mapper
@Repository
public interface OrderMapper { //处理订单
    int insertOrder(OrderEntity orderEntity);

    int updateQuantity(Long orderId, Integer quantity,BigDecimal totalPrice);

    OrderEntity selectById(Long orderId);

    void updateOrder(OrderEntity orderEntity);

    int deleteAll();

    OrderEntity selectByOrderNo(String outTradeNo);
}
