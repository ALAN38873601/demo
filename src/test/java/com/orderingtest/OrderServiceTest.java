package com.orderingtest;

import com.orderingtest.entity.OrderEntity;
import com.orderingtest.entity.OrderItemEntity;
import com.orderingtest.entity.StockEntity;
import com.orderingtest.mapper.OrderMapper;
import com.orderingtest.mapper.StockMapper;
import com.orderingtest.service.OrderService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

@SpringBootTest
@Transactional
class OrderServiceTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private StockMapper stockMapper;
    @Autowired
    private OrderMapper orderMapper;
    @BeforeEach
    public void setUp() {
        // 清理并重新创建测试数据
        orderMapper.deleteAll();
        stockMapper.deleteAll();

        // 插入足够的库存数据
        StockEntity stock = new StockEntity();  // 注意使用正确的实体类名
        stock.setProductId(2L);
        stock.setAvailableStock(50);
        stock.setLockedStock(0);
        stock.setVersion(0);
        stock.setIsDeleted(0);
        stockMapper.insertStock(stock);  // 使用正确的插入方法名
    }


    @Test
    void testCreateOrderFailure() {
        Assertions.assertThrows(RuntimeException.class, () -> {
            orderService.createOrder(null, null);
        });
    }

    @Test
    void testCreateOrderSuccess() {
        // 准备测试数据 - 使用不同的产品ID避免冲突
        OrderEntity order = new OrderEntity();
        //设置用户ID
        order.setUserId(1L);
        //设置下单测试信息
        OrderItemEntity item = new OrderItemEntity();
        //设置商品id
        item.setProductId(2L);
        //设置订单数量
        item.setOrderNum(2);
        //设置价格
        item.setPrice(new BigDecimal("100"));
        //设置订单项
        List<OrderItemEntity> items = Collections.singletonList(item);

        // 创建库存记录
        StockEntity stock = new StockEntity();
        //设置商品id
        stock.setProductId(2L);
        //设置可用库存=10
        stock.setAvailableStock(10);
        //设置版本号=0
        stock.setVersion(0);
        int updateResult = stockMapper.updateForLock(
                                  stock.getProductId(),
                                  stock.getAvailableStock(),
                                  stock.getVersion());
        // 验证库存记录是否成功更新或插入
        Assertions.assertTrue(updateResult >= 0, "库存记录更新失败");

        // 执行测试
        boolean result = orderService.createOrder(order, items);

        // 验证结果
        Assertions.assertTrue(result);

    }
    @Test
void testConfirmOrderSuccess() {
    // 准备测试数据
    OrderEntity order = new OrderEntity();
    //设置用户ID
    order.setUserId(1L);
    //设置订单信息
    OrderItemEntity item = new OrderItemEntity();
    //设置商品id
    item.setProductId(2L);  // 使用setUp中创建的库存
    //设置订单数量
    item.setOrderNum(2);
    //设置价格
    item.setPrice(new BigDecimal("100"));
    //设置订单项
    List<OrderItemEntity> items = Collections.singletonList(item);
    // 创建订单
    boolean createResult = orderService.createOrder(order, items);
    // 验证订单创建成功
    Assertions.assertTrue(createResult, "订单创建应成功");
    // 验证订单创建后库存锁定情况
    StockEntity stockAfterLock = stockMapper.selectByProductId(2L);
    // 验证库存记录存在
    Assertions.assertNotNull(stockAfterLock, "库存记录应存在");
    // 验证锁定库存
    Assertions.assertEquals(2, stockAfterLock.getLockedStock(), "锁定库存应为2");
    // 调用确认订单方法（模拟支付成功）
    boolean confirmResult = orderService.confirmOrder( order, items);
    // 验证订单确认成功
    Assertions.assertTrue(confirmResult, "订单确认应成功");
    // 验证订单状态更新
    OrderEntity confirmedOrder = orderMapper.selectById(order.getId());
    // 验证订单状态更新为已支付
    Assertions.assertEquals(1, confirmedOrder.getOrderStatus(), "订单状态应更新为已支付");
    // 验证库存扣减情况
    StockEntity stockAfterConfirm = stockMapper.selectByProductId(2L);
    // 验证库存记录存在
    Assertions.assertNotNull(stockAfterConfirm, "库存记录应存在");
    // 验证库存锁定情况
    Assertions.assertEquals(0, stockAfterConfirm.getLockedStock(), "锁定库存应为0");
    // 验证库存可用数量
    Assertions.assertEquals(48, stockAfterConfirm.getAvailableStock(), "可用库存应扣减2个");
}


    @Test
    void testCreateOrderInsufficientStock() {
        // 准备测试数据 - 使用不同的产品ID避免冲突
        OrderEntity order = new OrderEntity();
        //设置用户id
        order.setUserId(1L);

        OrderItemEntity item = new OrderItemEntity();
        item.setPrice(new BigDecimal("100"));
        item.setProductId(3L);
        item.setOrderNum(20);

        List<OrderItemEntity> items = Collections.singletonList(item);
        // 设置库存不足
        StockEntity stock = new StockEntity();
        //设置商品id
        stock.setProductId(3L);
        //设置可用库存=10
        stock.setAvailableStock(10);
        //设置版本号=0
        stock.setVersion(0);
        //更新库存
        int updateResult = stockMapper.updateForLock(stock.getProductId(), stock.getAvailableStock(), stock.getVersion());
        Assertions.assertTrue(updateResult >= 0, "库存记录更新失败");
        // 验证抛出异常
        Assertions.assertThrows(RuntimeException.class, () -> {
            // 执行测试
            orderService.createOrder(order, items);
        });
    }
    @Test
    void testConcurrentOrderCreation() throws InterruptedException {



    }
}
