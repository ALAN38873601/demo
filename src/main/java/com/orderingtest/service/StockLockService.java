package com.orderingtest.service;

import com.orderingtest.entity.StockEntity;
import com.orderingtest.entity.StockLockDetail;
import com.orderingtest.mapper.StockLockMapper;
import com.orderingtest.mapper.StockMapper;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;

import java.util.Date;
@Service
public class StockLockService {
    @Autowired
    private StockMapper stockMapper;
    @Autowired
    private StockLockMapper stockLockMapper;
    private static final int LOCK_STATUS_PENDING = 0;
    private static final int MAX_RETRIES = 3;
    private static final int RETRY_DELAY_MS = 300;
    private static final Logger logger = LoggerFactory.getLogger(StockLockService.class);

    @Transactional(rollbackFor = Exception.class,
                    propagation = Propagation.REQUIRES_NEW,
                    isolation = Isolation.READ_COMMITTED)
    public void lockStockWithRetry(Long productId, Integer orderNum, Long orderId) {
        int retryCount = 0;
        StockEntity latestStock;
        while (retryCount < MAX_RETRIES) {
            try {
                // 每次重试都重新查询最新库存（获取最新version）
                latestStock = stockMapper.selectByProductId(productId);
                if (latestStock == null || latestStock.getAvailableStock() < orderNum) {
                    logger.error("商品库存不足：{}，剩余库存：{}，需锁定：{}",
                            productId, latestStock == null ? 0 : latestStock.getAvailableStock(), orderNum);
                    throw new RuntimeException("商品ID:" + productId + " 库存不足");
                }

                // 尝试锁定库存（乐观锁）
                int updated = stockMapper.updateForLock(productId, orderNum, latestStock.getVersion());
                if (updated > 0) {
                    logger.info("锁定库存成功：商品id：{},当前版本号：{}", productId, latestStock.getVersion());

                    // 校验是否已存在该订单+商品的锁定记录
                    StockLockDetail existingLock = stockLockMapper.selectByOrderIdAndProductId(orderId, productId);
                    if (existingLock != null) {
                        logger.warn("订单ID:{} 商品ID:{} 已存在库存锁定记录，无需重复插入", orderId, productId);
                        return;
                    }

                    // 记录锁定详情
                    StockLockDetail stockLockDetail = new StockLockDetail();
                    stockLockDetail.setProductId(productId);
                    stockLockDetail.setOrderId(orderId);
                    stockLockDetail.setLockNum(orderNum);
                    stockLockDetail.setLockStatus(LOCK_STATUS_PENDING);
                    stockLockDetail.setCreateTime(new Date());
                    stockLockMapper.insertStockLock(stockLockDetail);
                    return; // 锁定成功，直接返回
                } else {
                    // 乐观锁冲突，准备重试
                    retryCount++;
                    logger.warn("乐观锁更新失败，准备重试：产品ID={}，当前版本号={}，重试次数={}",
                            productId, latestStock.getVersion(), retryCount);

                    // 达到最大重试次数，直接抛出异常
                    if (retryCount >= MAX_RETRIES) {
                        logger.error("锁定失败，已达最大重试次数：{}", productId);
                        throw new RuntimeException("商品ID:" + productId + " 库存锁定失败，并发冲突");
                    }

                    // 重试延迟，避免高频重试（延迟时间随重试次数递增）
                    Thread.sleep((long) RETRY_DELAY_MS * retryCount);
                    latestStock = stockMapper.selectByProductId(productId);
                    logger.info("重试前刷新版本号：商品id：{}，最新version：{}", productId, latestStock.getVersion());

                }
            } catch (InterruptedException e) {
                // 线程中断异常，直接抛出终止流程
                Thread.currentThread().interrupt();
                logger.error("重试线程中断：商品ID={}", productId);
                throw new RuntimeException("商品ID:" + productId + " 库存锁定重试中断");
            } catch (RuntimeException e) {
                // 非乐观锁异常（库存不足等），直接抛出终止整个订单
                logger.error("库存锁定异常：商品ID={}，原因={}", productId, e.getMessage());
                throw e;
            }
        }
    }
}
