package com.orderingtest.mapper;

import com.orderingtest.entity.OrderItemEntity;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface OrderItemMapper {
    int insertOrderItem(OrderItemEntity orderItemEntity);

    List<OrderItemEntity> selectByOrderId(Long orderId);
}
