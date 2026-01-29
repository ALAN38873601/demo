package com.orderingtest.service;

import com.orderingtest.entity.*;
import com.orderingtest.mapper.*;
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
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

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

    @Autowired
    private ProductMapper productMapper;
    @Autowired
    private StockLockService stockLockService;

    private static final int ORDER_STATUS_PENDING = 0; //订单状态：0-待支付
    private static final int ORDER_STATUS_CONFIRMED = 1; //订单状态：1-已支付
    private static final int LOCK_STATUS_PENDING = 0; //锁定状态：0-待锁定
    private static final int LOCK_STATUS_CONFIRMED = 1; //锁定状态：1-已锁定
    private static final int MAX_RETRIES = 3; //最大重试次数
    private static final int RETRY_DELAY_MS = 300; //重试延迟时间（毫秒）
    private static final Logger logger = LoggerFactory.getLogger(OrderService.class);

    private String generateOrderNo() {
        // 生成唯一订单编号
        // 格式: ORD + 时间戳 + 随机数
        return "ORD" + System.currentTimeMillis() + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }
    @Transactional(rollbackFor = Exception.class)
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
            Long productId = item.getProductId();
            Integer orderNum = item.getOrderNum();

            //验证商品 id和 下单数量不能为空
            if (productId == null){
                logger.error("商品ID不能为空");
                throw new RuntimeException("商品ID不能为空");
            }
            if (orderNum == null || orderNum <= 0) {
                logger.error("订单数量不能为空");
                throw new RuntimeException("订单数量不能为空");
            }
            ProductEntity product = productMapper.selectByProductId(productId);
            if (product == null){
                logger.error("商品不存在，商品 ID：{}",productId);
                throw new RuntimeException("商品不存在："+productId);
            }
            BigDecimal productPrice = product.getPrice();
            if(productPrice == null || productPrice.compareTo(BigDecimal.ZERO) <= 0){
                logger.error("商品价格无效，商品id：{}，价格：{}",productId,productPrice);
                throw new RuntimeException("商品价格无效"+productId);
            }
            item.setPrice(productPrice);
            BigDecimal ItemTotalPrice = productPrice.multiply(BigDecimal.valueOf(orderNum));
            totalPrice = totalPrice.add(ItemTotalPrice);

            logger.info("商品id{}，单价：{}，数量：{}，小计：{}",productId,productPrice,orderNum,ItemTotalPrice);
        }
//        for (OrderItemEntity item : orderItemList){
//            long productId = item.getProductId();
//            Integer orderNum = item.getOrderNum();
//            StockEntity stockEntity = stockMapper.selectByProductId(productId);
//            if (stockEntity == null){
//                logger.error("商品无库存记录，商品ID：{}",productId);
//                throw new RuntimeException("商品ID："+productId+"无库存记录");
//            }
//            if (stockEntity.getAvailableStock() < orderNum){
//                logger.error("商品库存不足，商品ID：{}",productId);
//                throw new RuntimeException("商品ID："+productId+"库存不足");
//            }
//        }
// 1. 提取所有商品ID（去重）
        List<Long> productIds = orderItemList.stream()
                .map(OrderItemEntity::getProductId)
                .distinct()
                .collect(Collectors.toList());

// 2. 批量查询库存
        List<StockEntity> stockList = stockMapper.selectByProductIds(productIds);
        Map<Long, StockEntity> stockMap = stockList.stream()
                .collect(Collectors.toMap(StockEntity::getProductId, s -> s));

// 3. 校验库存
        for (OrderItemEntity item : orderItemList) {
            Long productId = item.getProductId();
            Integer orderNum = item.getOrderNum();
            StockEntity stockEntity = stockMap.get(productId);

            if (stockEntity == null) {
                logger.error("商品无库存记录：{}", productId);
                throw new RuntimeException("商品ID:" + productId + " 无库存记录");
            }
            if (stockEntity.getAvailableStock() < orderNum) {
                logger.error("商品库存不足：{}，剩余库存：{}，需下单：{}",
                        productId, stockEntity.getAvailableStock(), orderNum);
                throw new RuntimeException("商品ID:" + productId + " 库存不足，剩余库存：" + stockEntity.getAvailableStock());
            }
        }
        //设置订单总价
        orderEntity.setTotalPrice(totalPrice);
        logger.info("订单总价：{}",totalPrice);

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

            stockLockService.lockStockWithRetry(item.getProductId(), item.getOrderNum(), orderEntity.getId());
        }
        return true;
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
                    logger.warn("重试过程被中断{}",e.getMessage());
                    throw new RuntimeException("重试过程被中断");
                }
            } catch (Exception e) {
                logger.error("库存扣减失败：{}", e.getMessage());
                throw new RuntimeException("库存扣减失败：" + e.getMessage());
            }
        }
        logger.error("库存扣减失败，重试次数已达上限");
        throw new RuntimeException("库存扣减失败，重试次数已达上限");
    }
}




