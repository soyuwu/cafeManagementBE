# Ứng dụng quản lý quán cà phê — Nghiệp vụ, Database và API

## 1. Tổng quan nghiệp vụ

Hệ thống không sử dụng máy POS chuyên dụng. Nhân viên sử dụng điện thoại hoặc máy tính cá nhân để thao tác trên ứng dụng.

Có hai luồng tạo đơn nhưng cùng sử dụng một hệ thống xử lý đơn hàng và thanh toán tại quầy:

- **Khách vãng lai:** gọi món trực tiếp tại quầy; nhân viên nhập đơn trên ứng dụng.
- **Khách hàng thường xuyên:** sử dụng ứng dụng Android để tự đặt món khi đang ngồi tại bàn; nhân viên pha chế và mang đồ uống đến bàn.
- **Nhân viên:** nhận đơn, quản lý trạng thái, xác nhận thanh toán và xử lý đơn tại quầy.
- **Chủ quán / Quản lý:** quản lý sản phẩm, nhân viên và xem báo cáo.

### 1.1. Luồng A — Khách vãng lai

1. Khách gọi món trực tiếp với nhân viên.
2. Nhân viên dùng ứng dụng trên thiết bị cá nhân để chọn món, size, đường, đá, topping và ghi chú.
3. Backend tạo đơn, lưu vào cơ sở dữ liệu và sinh mã đơn.
4. Khách thanh toán tại quầy bằng tiền mặt hoặc chuyển khoản QR.
5. Nhân viên theo dõi trạng thái pha chế và phục vụ khách.

### 1.2. Luồng B — Khách hàng thường xuyên

1. Khách đăng nhập, chọn bàn đang ngồi và xem menu.
2. Khách tùy chỉnh đồ uống, thêm vào giỏ hàng và xác nhận đặt món.
3. Backend tạo đơn với `payment_status = UNPAID` và `order_status = PENDING`.
4. Nhân viên nhận đơn, pha chế và cập nhật tiến trình trên ứng dụng.
5. Khi đồ uống hoàn thành, nhân viên mang đến bàn của khách.
6. Khách thanh toán tại quầy; nhân viên xác nhận thanh toán trên ứng dụng.

### 1.3. Quy tắc nghiệp vụ

- Không sử dụng máy POS chuyên dụng; nhân viên dùng thiết bị cá nhân.
- Cả hai luồng tạo đơn đều đi qua backend Spring Boot và lưu trong MySQL.
- Phân biệt nguồn đơn qua `order_source`: `STAFF` hoặc `CUSTOMER_APP`.
- Tách trạng thái đơn hàng khỏi trạng thái thanh toán.
- Đơn khách tự đặt tại bàn phải gắn với bàn; đơn do nhân viên tạo tại quầy có thể không gắn bàn.
- Với thanh toán tại quầy, chỉ đánh dấu đã thanh toán khi nhân viên xác nhận thực tế.
- Quy tắc hủy đề xuất: chỉ cho phép hủy trước khi chuyển sang `PREPARING`, trừ ngoại lệ do quản lý có quyền xử lý.
- `customer_id` biểu thị người mua; `created_by` biểu thị nhân viên thao tác tạo đơn. Với đơn do khách tự đặt, `created_by` có thể để `NULL`.

## 2. Database MySQL

### 2.1. Các bảng chính

| Bảng | Mục đích |
|---|---|
| `users` | Tài khoản khách hàng, nhân viên và quản lý |
| `categories` | Danh mục đồ uống |
| `products` | Sản phẩm, giá bán và trạng thái còn hàng |
| `product_options` | Tùy chọn size, đường, đá, topping nếu cần quản lý riêng |
| `cafe_tables` | Danh sách bàn và trạng thái bàn |
| `orders` | Thông tin chung của đơn hàng |
| `order_items` | Các món trong đơn, số lượng, giá tại thời điểm đặt và tùy chỉnh |
| `payments` | Thanh toán, phương thức và nhân viên xác nhận |
| `order_status_history` | Lịch sử chuyển trạng thái, người thực hiện và thời gian |

> Để đơn giản hóa MVP, có thể chưa tạo `product_options`; các tùy chỉnh có thể lưu dưới dạng JSON trong `order_items`.

### 2.2. Bảng `orders` đề xuất

| Trường | Kiểu dữ liệu gợi ý | Ý nghĩa |
|---|---|---|
| `id` | `BIGINT` | Khóa chính |
| `order_code` | `VARCHAR(30)` | Mã đơn hiển thị |
| `order_source` | `VARCHAR(20)` | `STAFF` hoặc `CUSTOMER_APP` |
| `customer_id` | `BIGINT`, nullable | Tài khoản khách đặt đơn |
| `created_by` | `BIGINT`, nullable | Nhân viên tạo đơn; có thể null nếu khách tự đặt |
| `table_id` | `BIGINT`, nullable | Bàn phục vụ; bắt buộc với đơn khách tự đặt tại bàn |
| `order_status` | `VARCHAR(20)` | Trạng thái xử lý đơn |
| `payment_status` | `VARCHAR(20)` | Trạng thái thanh toán |
| `subtotal` | `DECIMAL(12,2)` | Tổng tiền hàng |
| `discount_amount` | `DECIMAL(12,2)` | Tiền giảm giá |
| `total_amount` | `DECIMAL(12,2)` | Tổng tiền phải trả |
| `note` | `VARCHAR(500)` | Ghi chú chung |
| `created_at` | `DATETIME` | Thời điểm tạo đơn |
| `paid_at` | `DATETIME`, nullable | Thời điểm xác nhận thanh toán |
| `served_at` | `DATETIME`, nullable | Thời điểm giao món |

`customer_id` và `created_by` có ý nghĩa khác nhau: ai là người mua và ai là người thao tác tạo đơn.

### 2.3. Trạng thái đơn hàng

#### `order_status`

Luồng thành công:

`PENDING` → `PREPARING` → `READY` → `SERVED`

Trạng thái kết thúc riêng: `CANCELLED`.

- `PENDING`: đơn mới, chờ xử lý.
- `PREPARING`: đang pha chế.
- `READY`: món đã hoàn thành, chờ giao.
- `SERVED`: món đã được giao đến khách.
- `CANCELLED`: đơn đã hủy.

#### `payment_status`

Luồng thanh toán cơ bản:

`UNPAID` → `PAID`

Có thể bổ sung `REFUNDED` nếu hệ thống hỗ trợ hoàn tiền.

**Ví dụ:** đồ uống đã được giao nhưng khách chưa thanh toán:

- `order_status = SERVED`
- `payment_status = UNPAID`

Sau khi khách thanh toán tại quầy và nhân viên xác nhận, cập nhật `payment_status = PAID`.

### 2.4. Bảng `payments` đề xuất

| Trường | Ý nghĩa |
|---|---|
| `id` | Khóa chính |
| `order_id` | Đơn hàng liên quan |
| `method` | `CASH` hoặc `BANK_TRANSFER` |
| `amount` | Số tiền đã nhận |
| `payment_status` | Trạng thái giao dịch |
| `confirmed_by` | Nhân viên xác nhận thanh toán |
| `confirmed_at` | Thời điểm xác nhận |
| `reference_code` | Mã giao dịch ngân hàng nếu có |

Thiết kế cho phép lưu nhiều bản ghi thanh toán cho một đơn nếu sau này hỗ trợ thanh toán kết hợp. Trong MVP, có thể giới hạn một khoản thanh toán thành công cho mỗi đơn.

## 3. REST API Spring Boot

Các endpoint bên dưới là thiết kế đề xuất, chưa phải những endpoint đã được triển khai.

### 3.1. API khách hàng thường xuyên

| Method | Endpoint | Chức năng |
|---|---|---|
| `POST` | `/api/auth/login` | Đăng nhập |
| `GET` | `/api/menu/categories` | Lấy danh mục |
| `GET` | `/api/menu/products` | Lấy menu và sản phẩm còn hàng |
| `GET` | `/api/tables/available` | Xem bàn có thể chọn |
| `POST` | `/api/orders` | Tạo đơn tự đặt tại bàn |
| `GET` | `/api/orders/my` | Xem lịch sử đơn của mình |
| `GET` | `/api/orders/{id}` | Xem chi tiết đơn |
| `GET` | `/api/orders/{id}/status` | Xem trạng thái đơn |

#### Ví dụ request tạo đơn

```json
{
  "tableId": 5,
  "items": [
    {
      "productId": 12,
      "quantity": 2,
      "options": {
        "size": "L",
        "sugar": 50,
        "ice": 50,
        "toppings": ["pearl"]
      },
      "note": "Ít đá"
    }
  ],
  "note": ""
}
```

Backend cần lấy khách hàng từ thông tin xác thực, lấy giá từ database và tự tính tổng tiền. Không tin giá hoặc `customerId` do ứng dụng client gửi lên.

#### Ví dụ response tạo đơn

```json
{
  "orderCode": "CF20261013001",
  "orderStatus": "PENDING",
  "paymentStatus": "UNPAID",
  "tableId": 5,
  "totalAmount": 95000
}
```

### 3.2. API nhân viên

| Method | Endpoint | Chức năng |
|---|---|---|
| `POST` | `/api/staff/orders` | Tạo đơn tại quầy thay khách |
| `GET` | `/api/staff/orders` | Xem danh sách đơn cần xử lý |
| `GET` | `/api/staff/orders/{id}` | Xem chi tiết đơn |
| `PATCH` | `/api/staff/orders/{id}/status` | Cập nhật trạng thái đơn |
| `POST` | `/api/staff/orders/{id}/payments` | Ghi nhận thanh toán |
| `GET` | `/api/staff/orders/{id}/payments` | Xem thanh toán của đơn |
| `PATCH` | `/api/staff/products/{id}/availability` | Cập nhật tình trạng còn hàng |

#### Ví dụ request cập nhật trạng thái

```json
{
  "status": "PREPARING"
}
```

Backend cần kiểm tra quyền nhân viên và quy tắc chuyển trạng thái trước khi cập nhật.

#### Ví dụ request ghi nhận thanh toán

```json
{
  "method": "CASH",
  "amount": 95000
}
```

Backend xác định nhân viên đang đăng nhập để ghi vào `confirmed_by`, kiểm tra số tiền hợp lệ và cập nhật thanh toán trong một transaction.

### 3.3. API quản lý

| Method | Endpoint | Chức năng |
|---|---|---|
| `POST` | `/api/admin/products` | Thêm sản phẩm |
| `PUT` | `/api/admin/products/{id}` | Chỉnh sửa sản phẩm |
| `GET` | `/api/admin/reports/revenue` | Báo cáo doanh thu |
| `GET` | `/api/admin/reports/top-products` | Top sản phẩm bán chạy |
| `GET` | `/api/admin/reports/payments` | Thống kê tiền mặt và chuyển khoản |
| `GET` | `/api/admin/staff` | Danh sách nhân viên |
| `POST` | `/api/admin/staff` | Tạo nhân viên |

Lịch làm, QR chấm công, bảng lương và xuất Excel có thể được bổ sung ở giai đoạn sau.

## 4. Đồng bộ trạng thái giữa các thiết bị

Khi khách tự đặt món, nhân viên cần nhìn thấy đơn mới; khi nhân viên cập nhật trạng thái, ứng dụng khách cần được cập nhật.

- **MVP:** ứng dụng gọi API lấy danh sách đơn định kỳ khi màn hình danh sách đang mở.
- **Nâng cấp:** dùng WebSocket hoặc push notification để báo đơn mới và cập nhật trạng thái nhanh hơn.

MySQL là nguồn dữ liệu chính. Không chỉ lưu trạng thái đơn trong `ViewModel` hoặc trên thiết bị nhân viên.

## 5. Kiến trúc code

### Android — Kotlin

- Jetpack Compose
- Navigation Compose
- MVVM
- ViewModel
- StateFlow
- Retrofit
- Coroutines

### Backend — Spring Boot Kotlin

Cấu trúc xử lý:

`Controller` → `Service` → `Repository` → `MySQL`

Các quy tắc tạo đơn, tính tiền, cập nhật trạng thái và xác nhận thanh toán nên nằm trong `Service`. Cả luồng khách tự đặt và nhân viên tạo đơn cùng sử dụng các nghiệp vụ này để tránh tính tiền hoặc xử lý trạng thái không nhất quán.

## 6. Thứ tự triển khai đề xuất

1. Thiết kế các bảng `users`, `products`, `cafe_tables`, `orders`, `order_items`, `payments`.
2. Làm API tạo đơn cho cả khách hàng và nhân viên.
3. Phát triển giao diện Android cho khách hàng.
4. Phát triển giao diện nhân viên nhận đơn, cập nhật trạng thái và xác nhận thanh toán.
5. Thêm chức năng quản lý và báo cáo.
6. Bổ sung lịch làm, QR chấm công, bảng lương và xuất Excel ở giai đoạn tiếp theo.
