# Long-chan

Ứng dụng Android **chỉ đọc** cho 4chan, hiển thị bình luận dạng **cây** giống Reddit để dễ theo dõi ai đang trả lời ai.

*A read-only Android 4chan reader with Reddit-style threaded (tree) replies, light/dark theme, on-device translation, and an English / Vietnamese interface.*

> Ứng dụng không chính thức, không liên quan tới 4chan. Dữ liệu lấy từ [API công khai chỉ đọc của 4chan](https://github.com/4chan/4chan-API).

## Tính năng

- **Cây bình luận** dựng từ các trích dẫn `>>123`:
  - Bài trích nhiều bài sẽ hiện dưới **từng** bài đó; bản lặp được thu gọn sẵn để không tràn màn hình.
  - Chip `↪ >>123` trên mỗi bài, bấm vào là nhảy tới bài được trả lời và tô sáng.
  - Chạm phần đầu bài để thu gọn/mở nhánh. Có nút chuyển giữa dạng **Cây** và **Phẳng**.
- **Sáng / Tối / Theo hệ thống.**
- Giao diện **tiếng Việt và tiếng Anh**: tự theo ngôn ngữ điện thoại, hoặc chọn trong Cài đặt.
- Danh sách board, ghim board yêu thích ⭐; catalog dạng thẻ, sắp xếp theo bump / số trả lời / mới tạo.
- **Dịch** từng bài ngay trên máy bằng Google ML Kit (mặc định theo ngôn ngữ của máy, đổi được trong Cài đặt). Bản gốc hiển thị mặc định, nút "Dịch" nằm dưới mỗi bài.
- Ảnh trong thread tự tải **bản gốc nét** khi dùng Wi-Fi; có chế độ **tiết kiệm dữ liệu** chỉ hiện ảnh thu nhỏ.
- Xem ảnh (chụm/chạm đúp để phóng to, vuốt qua lại), phát webm/mp4, **tải xuống** vào `Downloads/Long-chan`.
- Greentext, spoiler (chạm để hiện), link bấm được.

Không hỗ trợ đăng bài / captcha (chỉ đọc).

## Tải về

Xem mục [Releases](../../releases) để tải file APK. Bản build sẵn dành cho máy chip **arm64** (hầu hết điện thoại từ ~2017 trở đi).

## Build từ mã nguồn

Yêu cầu: JDK 17+ và Android SDK (platform `android-37.1`).

```bash
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew :app:testDebugUnitTest   # chạy unit test
./gradlew :app:assembleDebug       # APK debug
```

Để build bản release có ký, tạo `keystore.properties` ở thư mục gốc (không commit file này):

```properties
storeFile=../your.keystore
storePassword=...
keyAlias=...
keyPassword=...
```

rồi chạy `./gradlew :app:assembleRelease`.

## Công nghệ

Kotlin, Jetpack Compose (Material 3), Navigation Compose, OkHttp, kotlinx.serialization, Coil 3, Media3 ExoPlayer, DataStore, Google ML Kit (Translate + Language ID).

Tài liệu thiết kế: [`docs/design/`](docs/design/).
