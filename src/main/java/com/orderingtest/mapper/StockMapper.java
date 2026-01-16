package com.orderingtest.mapper;

import com.orderingtest.entity.StockEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface StockMapper {
    // 查询可用库存
    StockEntity selectByProductId(Long productId);
    // 更新库存（减少可用库存，增加锁定库存）
    int updateForLock(@Param("productId") Long productId,
                      @Param("lockedStock") Integer lockedStock,
                      @Param("currentVersion") Integer currentVersion);


    // 释放库存（减少锁定库存）
    int updateForUnlock(@Param("productId") Long productId,
                       @Param("lockedStock") Integer lockedStock,
                       @Param("version") Long version);

    int deleteAll();

    int insertStock(StockEntity stockEntity);

    int updateStockAfterConfirm(@Param("lockNum") Integer lockNum,
                                @Param("productId") Long productId,
                                @Param("version") Integer version);
}
