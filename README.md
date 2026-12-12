# Encore Flash

Nháy đèn flash khi có cuộc gọi và tin nhắn, cho BlackBerry 10 (đã thử trên BlackBerry Classic Q20, BB10 10.3.3).
App Android 4.3 chạy trên runtime Android của BB10, cùng họ với
[Encore Music](https://github.com/DangHHDang/encore-music).

Trang tải: https://danghhdang.github.io/encore-flash/

## Tính năng

- Nháy liên tục khi có cuộc gọi, kể cả khi màn hình tắt; dừng khi nghe máy hoặc hết chuông.
- Nháy 1, 2, 3 hoặc 5 lần khi có tin nhắn mới.
- Tốc độ nháy và thời gian nháy tối đa chọn được.
- Tùy chọn chỉ nháy khi máy để im lặng hoặc rung (đọc `/pps/services/notify/status` của BB10).
- Giờ yên lặng, kể cả khoảng giờ qua đêm.

## Cách hoạt động

- Đèn flash điều khiển qua `android.hardware.Camera` ở chế độ đèn pin, bật ngay khi mở camera để sáng sớm nhất.
- Cuộc gọi: broadcast `PHONE_STATE`. Khi màn hình tắt, receiver giữ máy thức đến khi service bắt đầu nháy,
  và service thử mở lại camera nếu bị từ chối lúc máy vừa thức.
- Tin nhắn: broadcast `SMS_RECEIVED`, và song song theo dõi số tin chưa đọc trong Hub
  (`/pps/services/pim/notifybar`). Hai đường báo cùng một tin thì chỉ nháy một lần.
- Chỉ một app được dùng đèn flash tại một thời điểm: gỡ các app nháy đèn khác.

## Build

```
powershell -ExecutionPolicy Bypass -File build.ps1        # build\EncoreFlash.apk
powershell -ExecutionPolicy Bypass -File start-server.ps1 # cắm USB, mở http://169.254.x.x:8003 trên máy
python tools\make_icon.py .                               # vẽ lại icon
```

Cần JDK 17 và Android SDK (build-tools 35.0.1, platform android-18) trong `D:\android`; không dùng Gradle.
`keystore\` không có trong repo: giữ bản sao riêng, mất khóa thì bản cập nhật phải gỡ app cũ trước.

Trang tải nằm trong `docs/` (GitHub Pages).
