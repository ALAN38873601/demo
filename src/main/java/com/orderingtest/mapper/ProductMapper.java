package com.orderingtest.mapper;

import com.orderingtest.entity.ProductEntity;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ProductMapper {
    ProductEntity selectByProductId(Long productId);

}
