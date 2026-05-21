package com.example.demo.product.mapper;

import com.example.demo.product.entity.ProductEntity;
import com.example.demo.product.entity.ProductStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Mapper
public interface ProductMapper {
    List<ProductEntity> search(
            @Param("keyword") String keyword,
            @Param("productCode") String productCode,
            @Param("status") ProductStatus status,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    int count(
            @Param("keyword") String keyword,
            @Param("productCode") String productCode,
            @Param("status") ProductStatus status
    );

    Optional<ProductEntity> findById(@Param("id") Long id);

    int update(
            @Param("id") Long id,
            @Param("name") String name,
            @Param("description") String description,
            @Param("price") BigDecimal price,
            @Param("stockQuantity") Integer stockQuantity
    );

    int updateStatus(@Param("id") Long id, @Param("status") ProductStatus status);
}
