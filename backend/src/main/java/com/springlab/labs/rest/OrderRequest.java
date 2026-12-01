package com.springlab.labs.rest;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

record OrderRequest(
        @NotNull(message = "Cần cung cấp mã sản phẩm")
        @Positive(message = "Mã sản phẩm phải lớn hơn 0")
        Long productId,

        @NotNull(message = "Cần cung cấp số lượng")
        @Min(value = 1, message = "Phải từ 1 đến 100")
        @Max(value = 100, message = "Phải từ 1 đến 100")
        Integer quantity,

        @NotBlank(message = "Tên khách hàng không được để trống")
        @Size(max = 80, message = "Tên khách hàng tối đa 80 ký tự")
        String customerName) {
}
