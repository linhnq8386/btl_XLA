# Ứng dụng Nâng Cao Độ Sáng và Làm Mịn Nền Ảnh Chân Dung

## Giới thiệu

Đây là chương trình triển khai thuật toán GrabCut và sử dụng mô hình hỗn hợp Gaussian trên Android Studio sử dụng thư viện OpenCV. Chương trình cho phép người dùng nâng cao độ sáng và làm mịn nền ảnh chân dung.

## Tính năng

![](image.png)

- Chọn ảnh từ trong thư viện.
- Nâng cao độ sáng và làm mờ theo mong muốn.
- Lưu ảnh sau khi xử lý xong vào thư viện.
- Xóa ảnh để chọn lại ảnh.
- Vẽ hình chữ nhật để xác định khu vực cần xử lý.
  ![](image-1.png)

## Yêu cầu

- Android 5.0 (API 21) trở lên.
- Cần tích hợp OpenCV (phiên bản 4.x hoặc cao hơn) để xử lý ảnh.

### Hướng dẫn cài đặt OpenCV nếu chưa có:

Tải và tích hợp OpenCV SDK (từ [trang chính thức OpenCV](https://opencv.org/releases/)) vào dự án:

- Thêm module OpenCV hoặc file `.aar` vào dự án.
- Cập nhật `build.gradle` (app level):
  ```gradle
  implementation files('libs/opencv-4.x.x-android-sdk.aar')
  ```
