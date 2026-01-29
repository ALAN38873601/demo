package com.orderingtest.mapper;

import com.orderingtest.entity.StockLockDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface StockLockMapper {
    void insertStockLock (StockLockDetail stockLockDetail);
    // 查询该订单下所有未确认的库存锁定记录
    List<StockLockDetail> selectByOrderIdAndStatus(@Param("orderId") Long orderId,
                                                   @Param("lockStatus") int lockStatus);

    // 确认库存锁定（订单确认后）
    void updateConfirmLock(@Param("orderId") Long orderId,
                           @Param("productId") Long productId);

    StockLockDetail selectByOrderIdAndProductId(@Param("orderId") Long orderId,
                                                @Param("productId") Long productId);





}
