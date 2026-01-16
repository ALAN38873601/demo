package com.orderingtest.service;

import com.orderingtest.entity.OrderEntity;
import com.orderingtest.entity.OrderItemEntity;
import com.orderingtest.entity.StockEntity;
import com.orderingtest.entity.StockLockDetail;
import com.orderingtest.mapper.OrderItemMapper;
import com.orderingtest.mapper.OrderMapper;
import com.orderingtest.mapper.StockLockMapper;
import com.orderingtest.mapper.StockMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {
    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private StockMapper stockMapper;

    @Autowired
    private StockLockMapper stockLockMapper;

    @Autowired
    private OrderItemMapper orderItemMapper;

    private static final int ORDER_STATUS_PENDING = 0; //订单状态：0-待支付
    private static final int ORDER_STATUS_CONFIRMED = 1; //订单状态：1-已支付
    private static final int LOCK_STATUS_PENDING = 0; //锁定状态：0-待锁定
    private static final int LOCK_STATUS_CONFIRMED = 1; //锁定状态：1-已锁定
    private static final int MAX_RETRIES = 3; //最大重试次数
    private static final int RETRY_DELAY_MS = 200; //重试延迟时间（毫秒）
    private static final Logger logger = LoggerFactory.getLogger(OrderService.class);

    private String generateOrderNo() {
        // 生成唯一订单编号
        // 格式: ORD + 时间戳 + 随机数
        return "ORD" + System.currentTimeMillis() + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }

    public boolean createOrder(OrderEntity orderEntity, List<OrderItemEntity> orderItemList) {
        orderEntity.setOrderNo(generateOrderNo());
        logger.info("订单编号：{}", orderEntity.getOrderNo()); //生成订单号
        orderEntity.setOrderStatus(ORDER_STATUS_PENDING);
        logger.info("订单状态：{}", orderEntity.getOrderStatus());

        int totalQuantity = 0;
        for (OrderItemEntity item : orderItemList){
            if (item != null && item.getOrderNum() > 0) { // Changed from item.getOrderNum() != null to item.getOrderNum() > 0
                totalQuantity += item.getOrderNum();
            }
        }
        orderEntity.setQuantity(totalQuantity);
        logger.info("订单总数量：{}",totalQuantity);
        //初始化订单价格
        BigDecimal totalPrice = BigDecimal.ZERO;
        //计算总价
        for (OrderItemEntity item : orderItemList) {
            //获取商品单价
            BigDecimal itemPrice = item.getPrice() != null ? item.getPrice() : BigDecimal.ZERO;
            //订单项总价
            totalPrice = totalPrice.add(itemPrice.multiply(BigDecimal.valueOf(item.getOrderNum())));
        }
        //设置总价
        orderEntity.setTotalPrice(totalPrice);
        logger.info("订单总价：{}", totalPrice);


        //设置订单创建时间
        Timestamp now = new Timestamp(System.currentTimeMillis());
        orderEntity.setCreatedAt(now);
        logger.info("设置创建时间：{}", now);
        orderEntity.setUpdatedAt(now);//设置更新时间
        logger.info("设置更新时间：{}", now);
        orderMapper.insertOrder(orderEntity);


        for (OrderItemEntity item : orderItemList) {
            item.setOrderId(orderEntity.getId());
            orderItemMapper.insertOrderItem(item);

            lockStockWithRetry(item.getProductId(), item.getOrderNum(), orderEntity.getId());
        }
        return true;
    }

    @Transactional(rollbackFor = Exception.class)
    public void lockStockWithRetry(Long productId, Integer quantity, Long orderId) {
        int retryCount = 0;
        while (retryCount < MAX_RETRIES) {
            try {
                // 查询库存
                StockEntity stockEntity = stockMapper.selectByProductId(productId);

                if (stockEntity == null || stockEntity.getAvailableStock() < quantity) {
                    logger.error("商品库存不足：{}", productId);
                    throw new RuntimeException("商品ID:" + productId+"库存不足");
                }

                    // 尝试锁定库存
                    int updated = stockMapper.updateForLock(productId, quantity, stockEntity.getVersion());
                    if (updated > 0) {
                        logger.info("锁定库存成功：商品id：{},当前版本号：{}", productId, stockEntity.getVersion());


                        // 记录锁定详情
                        StockLockDetail stockLockDetail = new StockLockDetail();
                        stockLockDetail.setProductId(productId);
                        stockLockDetail.setOrderId(orderId);
                        stockLockDetail.setLockNum(quantity);
                        stockLockDetail.setLockStatus(LOCK_STATUS_PENDING);
                        stockLockDetail.setCreateTime(new Date());
                        stockLockMapper.insertStockLock(stockLockDetail);
                        return;
                    } else {
                        logger.warn("乐观锁更新失败，准备重试：产品ID={}，当前版本号={}",
                                productId, stockEntity.getVersion());
                        retryCount++;
                        if (retryCount >= MAX_RETRIES) {
                            logger.warn("锁定失败，已达最大重试次数");
                            throw new RuntimeException("锁定失败，已达最大重试次数");
                        }
                    }
                } catch (Exception e) {
                    retryCount++;
                    if (retryCount >= MAX_RETRIES) {
                        throw new RuntimeException("锁定失败，已达最大重试次数" + e.getMessage());
                    }
                    logger.warn("锁定失败，准备第{}次重试", retryCount);
                    try {
                        Thread.sleep((long) RETRY_DELAY_MS * retryCount);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException("重试中断");
                    }
                }
            }
        }




    @Transactional(rollbackFor = Exception.class)
    public boolean confirmOrder(OrderEntity orderEntity, List<OrderItemEntity> orderItemList) {
        int retryCount = 0;
        while (retryCount < MAX_RETRIES) {
            try {
                // 获取订单信息
                OrderEntity order = orderMapper.selectById(orderEntity.getId());
                // 获取锁定的库存详情
                List<StockLockDetail> lockDetails = stockLockMapper.selectByOrderIdAndStatus(orderEntity.getId(), 0);

                for (StockLockDetail lockDetail : lockDetails) {
                    // 更新库存：减少锁定库存，但不增加可用库存（因为已售出）
                    StockEntity stock = stockMapper.selectByProductId(lockDetail.getProductId());

                    int updated = stockMapper.updateStockAfterConfirm(
                            lockDetail.getLockNum(),
                            lockDetail.getProductId(),
                            stock.getVersion()
                    );
                    logger.info("");

                    if (updated == 0) {
                        logger.error("库存更新失败，可能存在并发问题");
                        throw new RuntimeException("库存更新失败，可能存在并发问题");
                    }
                }

                // 更新锁定详情状态为已确认
                stockLockMapper.updateConfirmLock(orderEntity.getId(), (long) LOCK_STATUS_CONFIRMED);
                // 更新订单状态为已确认
                order.setOrderStatus(ORDER_STATUS_CONFIRMED);
                orderMapper.updateOrder(order);
                return true;
            } catch (OptimisticLockingFailureException e) {
                retryCount++;
                logger.info("库存扣减失败，正在重试..." + retryCount + "次");
                if (retryCount >= MAX_RETRIES) {
                    throw new RuntimeException("库存扣减失败，重试次数已达上限:" + e.getMessage());
                }
                // 重试前等待短暂时间，避免过于频繁的重试
                try {
                    Thread.sleep(RETRY_DELAY_MS);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("重试过程被中断");
                }
            } catch (Exception e) {
                throw new RuntimeException("库存扣减失败：" + e.getMessage());
            }
        }
        throw new RuntimeException("库存扣减失败，重试次数已达上限");
    }
}




