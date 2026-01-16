package com.orderingtest.controller;

import com.orderingtest.dto.ConfirmOrderResponse;
import com.orderingtest.dto.CreateOrderRequest;
import com.orderingtest.dto.CreateOrderResponse;
import com.orderingtest.entity.*;
import com.orderingtest.mapper.OrderItemMapper;
import com.orderingtest.mapper.OrderMapper;
import com.orderingtest.service.OrderService;
import lombok.NoArgsConstructor;
import org.slf4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.*;
import org.slf4j.LoggerFactory;

@RestController
@RequestMapping("/api/order")
public class OrderController {
    private static final Logger logger = LoggerFactory.getLogger(OrderController.class);

    @Autowired
    private OrderService orderService;
    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private OrderItemMapper orderItemMapper;

    private static final int MAX_ORDER_ITEMS = 100;

    /**
     * 创建订单接口
     */
    @PostMapping("/create")
    // @RequestBody CreateOrderRequest request
    public ResponseEntity<?> createOrder(@RequestBody CreateOrderRequest request) {
        try {

            if (request == null) {
                return ResponseEntity.badRequest().body(new CreateOrderResponse(false, null, "请求参数不能为空"));
            }
            if (request.getUserId() == null) {
                return ResponseEntity.badRequest().body(new CreateOrderResponse(false, null, "用户 ID不能为空"));
            }
            if (request.getItems() == null) {
                return ResponseEntity.badRequest().body(new CreateOrderResponse(false, null, "订单项列表不能为空"));
            }
            //限制下单最大数量
            if (request.getItems().size() > MAX_ORDER_ITEMS) {
                return ResponseEntity.badRequest().body(new CreateOrderResponse(false, null, "订单项列表长度超出限制"));
            }
            for (CreateOrderRequest.OrderItem item : request.getItems()) {
                if (item.getProductId() == null || item.getOrderNum() == null || item.getPrice() == null) {
                    return ResponseEntity.badRequest().body(new CreateOrderResponse(false, null, "订单项参数不完整"));
                }
                if (item.getOrderNum() <= 0 || item.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
                    return ResponseEntity.badRequest().body(new CreateOrderResponse(false, null, "订单项数量或价格无效"));
                }
            }


            // 转换请求参数为实体类
            OrderEntity order = new OrderEntity();
            order.setUserId(request.getUserId());
            // 关联 订单项列表
            List<OrderItemEntity> orderItems = new ArrayList<>();
            for (CreateOrderRequest.OrderItem item : request.getItems()) {
                OrderItemEntity orderItem = new OrderItemEntity();
                orderItem.setProductId(item.getProductId());
                orderItem.setOrderNum(item.getOrderNum());
                orderItem.setPrice(item.getPrice());
                orderItems.add(orderItem);
            }
            boolean result = orderService.createOrder(order, orderItems);
            return ResponseEntity.ok(new CreateOrderResponse(result, order.getId()));
        } catch (Exception e) {
            // 避免暴露内部异常信息
            logger.error("系统内部错误", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new CreateOrderResponse(false, null, "系统内部错误"));
        }
    }

    /**
     * 确认订单接口（支付后调用）
     */
    // @PathVariable Long orderId
    @PostMapping("/confirm/{orderId}")
    // @RequestBody ConfirmOrderRequest request
    public ResponseEntity<?> confirmOrder(@PathVariable Long orderId) {
        // 排查
        try {
            //如果订单ID为空
            if (orderId == null) {
                //返回结果
                return ResponseEntity.badRequest().body(new ConfirmOrderResponse(false, null, "订单ID不能为空"));
            }
            OrderEntity order = new OrderEntity();
            // 关联 订单ID
            order.setId(orderId);
            // 关联 用户ID

            // 获取订单详情用于确认
            OrderEntity orderSelect = orderMapper.selectById(orderId);
            // 确认订单
            if (orderSelect == null) {
                // 订单不存在
                return ResponseEntity.badRequest().body(new ConfirmOrderResponse(false, orderId, "订单不存在"));
            }
            // 获取订单项
            List<OrderItemEntity> orderItems = orderItemMapper.selectByOrderId(orderId);
            // 确认订单
            boolean result = orderService.confirmOrder(order, orderItems);
            // 返回结果
            return ResponseEntity.ok(new ConfirmOrderResponse(result, orderId));
        } catch (Exception e) {// 处理异常
            // 返回结果
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    // 返回结果
                    .body(new ConfirmOrderResponse(false, orderId, e.getMessage()));
        }
    }
}


