INSERT INTO product (product_code, name, description, price, stock_quantity, status)
SELECT 'P1001', '演示手机', '支持 Agent 查询和修改的演示商品', 1999.00, 100, 'ON_SHELF'
WHERE NOT EXISTS (SELECT 1 FROM product WHERE product_code = 'P1001');

INSERT INTO product (product_code, name, description, price, stock_quantity, status)
SELECT 'P1002', '演示耳机', '用于上下架流程演示的商品', 299.00, 50, 'OFF_SHELF'
WHERE NOT EXISTS (SELECT 1 FROM product WHERE product_code = 'P1002');

INSERT INTO product (product_code, name, description, price, stock_quantity, status)
SELECT 'P1003', '演示键盘', '用于商品查询列表演示的商品', 499.00, 30, 'ON_SHELF'
WHERE NOT EXISTS (SELECT 1 FROM product WHERE product_code = 'P1003');
