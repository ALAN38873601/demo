package com.orderingtest.controller;

import com.orderingtest.entity.OrderEntity;
import com.orderingtest.entity.OrderItemEntity;
import com.orderingtest.mapper.OrderItemMapper;
import com.orderingtest.mapper.OrderMapper;
import com.orderingtest.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/pay/alipay")
public class AlipayNotifyController {
    private static final Logger logger = LoggerFactory.getLogger(AlipayNotifyController.class);
    private static final String SUCCESS = "success";
    private static final String FAILURE = "failure";
    @Autowired
    private OrderService orderService;
    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private OrderItemMapper orderItemMapper;

    @PostMapping("/notify")
    public String AlipayNotify(
            HttpServletRequest request,
            @RequestParam("out_trade_no") String outTradeNo, //订单编号orderNo
            @RequestParam("trade_status") String tradeStatus, //订单状态
            @RequestParam(required = false) String total_price
    ) {
        try {
            if (!"TRADE_SUCCESS".equals(tradeStatus)) {
                //tradeStatus:
                // TRADE_SUCCESS/TRADE_FAILURE/TRADE_CANNCEL
                logger.info("订单{}状态不一致", tradeStatus);
            }

            //根据订单编号查找订单
            OrderEntity order = orderMapper.selectByOrderNo(outTradeNo);
            if (order == null) {
                logger.info("订单{}不存在", outTradeNo);
                return (FAILURE+"订单不存在"); // 订单不存在
            }
            Long orderId = order.getId(); // 获取数据库中的订单编号

            //确认订单
            OrderEntity orderEntity = new OrderEntity();
            orderEntity.setId(orderId);

            java.util.List<OrderItemEntity> orderItems = orderItemMapper.selectByOrderId(orderId);
            boolean result = orderService.confirmOrder(orderEntity, orderItems);
            if (result) {
               logger.info("订单{}支付成功",orderId);
               logger.info("库存已扣减：订单id：{}",orderId);
                return SUCCESS;
            } else {
                logger.info("订单{}支付失败",orderId);
                return FAILURE;
            }
        } catch (Exception e) {
            return FAILURE;
        }
    }
}



