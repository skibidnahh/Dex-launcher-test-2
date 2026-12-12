# DeX Launcher (Jetpack Compose)

**DeX Launcher** là trình khởi chạy (Android Home Launcher) viết bằng **Kotlin + Jetpack Compose (Material 3)**, mang lại trải nghiệm máy tính để bàn kiểu **Samsung DeX / One UI** kết hợp cơ chế khởi chạy cửa sổ nổi (Freeform) từ dự án mã nguồn mở **Open Android DeX**, hỗ trợ chuyển đổi linh hoạt giữa chế độ **DeX Desktop** và **Tablet Mode**.

---

## 1. Công dụng & Tính năng chính

### 🖥️ Màn hình Desktop 14×7, Widget 4 góc, Icon Pack & Đổi icon 3 nguồn
- **Lưới vô hình 14×7 (`GridSpec`)**: Tự động tính kích thước ô và hút icon/widget vào ô trống gần nhất (`freeCell`), có khung nét đứt xem trước vị trí rơi.
- **Nhấn giữ phóng to +0.5x (`1.5f`) & Thao tác nhanh**:
  - Nhấn giữ (~360ms) vào ứng dụng hoặc widget để phóng to **1.5 lần** kèm menu **Thao tác nhanh (`QuickActionPopover`)** ngay bên cạnh.
  - Khi vẫn đang giữ ngón tay: kéo để di chuyển trên lưới; thả ra ở vị trí mới sẽ tự động gắn vào ô trống gần nhất. Kéo icon app xuống sát đáy Taskbar để gỡ khỏi Desktop.
  - Nếu giữ rồi thả tại chỗ: giữ nguyên menu thao tác nhanh để chọn hành động; chạm ra ngoài để ẩn.
- **Kéo 4 góc Widget tự do trực tiếp trên lưới**: Khi chọn hoặc giữ bất kỳ widget nào, 4 tay cầm ở 4 góc hiển thị ngay trên Desktop để kéo giãn/thu gọn trực tiếp theo ô lưới `14×7`.
- **Icon Pack toàn hệ thống & Tuỳ biến icon 3 nguồn (`CustomIconPickerDialog`)**:
  - Quét và áp dụng các gói **Icon Pack** chuẩn ADW / Nova / Apex / Go (`appfilter.xml`, `drawable.xml`, `iconback`/`iconmask`/`iconupon`/`scale`) kèm bộ nhớ đệm đĩa (`filesDir/pack_cache`).
  - Đổi icon cho từng ứng dụng từ **3 nguồn**: (1) Duyệt & tìm trong Gói icon, (2) Sao chép icon từ bất kỳ ứng dụng nào đã cài, (3) Chọn ảnh từ thư viện (crop vuông 192×192 PNG). Độ ưu tiên hiển thị: **Icon tuỳ chỉnh riêng > Icon Pack toàn cục > Icon hệ thống gốc**.
  - Tuỳ chỉnh kích thước icon toàn cục **24dp – 128dp**, cỡ chữ **8sp – 20sp**, Zoom Desktop, và tỷ lệ từng icon riêng lẻ.
- **Nhấn giữ chỗ trống trên Desktop**: Thêm ứng dụng (Icon), mở kho **Thêm widget toàn thiết bị (`AppWidgetHost`)**, Đổi hình nền (Ảnh / Video), hoặc mở Cài đặt Samsung DeX.

### 🧭 Taskbar toàn hệ thống 2 tầng & Ẩn/hiện linh hoạt
- **Tầng 1 — `DexAccessibilityService` (`TYPE_ACCESSIBILITY_OVERLAY`)**: Tự động bám `instance` trong `onServiceConnected`, kiểm tra trạng thái chuẩn bằng `ComponentName.unflattenFromString` (3 trạng thái: `CONNECTED`, `ENABLED_NOT_CONNECTED`, `DISABLED`), hỗ trợ **Tự bật Trợ năng qua Shizuku**.
- **Tầng 2 — `OverlayTaskbarService` (không cần Trợ năng)**: Foreground Service (`foregroundServiceType="specialUse"`) dùng `TYPE_APPLICATION_OVERLAY` + `UsageStatsManager.queryEvents`, tự nhường khi Tầng 1 đang kết nối để không vẽ trùng.
- **Điều hướng & Ẩn/hiện trong app toàn màn hình**:
  - Nút **Trang chủ (`□`)** luôn chạy trực tiếp bằng `ACTION_MAIN` `CATEGORY_HOME` không phụ thuộc Trợ năng; nút **Đa nhiệm (`|||`)** & **Quay lại (`◁`)** hỗ trợ fallback qua Shizuku (`input keyevent`).
  - Hỗ trợ nút thu gọn **`⌄`** ở mép Taskbar hoặc **vuốt xuống** để thu thành tay nắm mỏng 6dp ở đáy màn hình (chạm / vuốt lên để mở lại), hẹn giờ **tự ẩn sau N giây** (3s / 5s / 10s / 15s), danh sách **ứng dụng ngoại lệ không hiện Taskbar nổi**, và tự khởi động lại sau khi reboot (`BootCompletedReceiver`).

### 🎛️ Quick Panel đồng bộ Android thật & Tích hợp Shizuku
- **Đồng bộ thời gian thực qua Android API + `NetworkCallback`**: Đọc & chỉnh trực tiếp **Âm lượng Media / Chuông / Thông báo / Báo thức**, **Độ sáng & Tự động**, **Chế độ chuông**, **Đèn pin (`CameraManager`)**, **Tự xoay**, **Không làm phiền (DND)** và tile **`Taskbar nổi`**.
- **Điều khiển trực tiếp qua Shizuku (`ShizukuUserService`)**: Khi đã cấp quyền Shizuku, các nút **Wi-Fi**, **Bluetooth**, **Dữ liệu di động**, **Chế độ máy bay**, **Vị trí**, **NFC**, **Điểm phát sóng**, **Tiết kiệm pin**, **Chế độ tối**, **Tự xoay**, **DND** thực thi trực tiếp bằng shell kèm trạng thái loading và thông báo lỗi chi tiết; khi chưa có Shizuku vẫn fallback về Android Panel / Settings kèm gợi ý rõ ràng.
- **Chế độ chỉnh sửa bằng nút Bút**: Kéo-thả đổi vị trí các nút, thêm/gỡ nút, ẩn/hiện & sắp xếp các khối nội dung.

### 🔒 Màn hình khóa & Trình chỉnh sửa đồng hồ WYSIWYG (10%–3000%)
- **Mở khóa tức thì & Luôn khóa khi tắt màn hình**: Tắt màn hình (`ACTION_SCREEN_OFF`) tự động đưa launcher về màn hình khóa và tạm dừng Video nền để tiết kiệm pin; chạm bất kỳ đâu trên màn hình chờ để mở khóa ngay.
- **Trình sửa đồng hồ WYSIWYG (`LockEdit`)**: Kéo đặt tự do mọi vị trí, **kéo 4 góc phóng to/thu nhỏ 10%–3000%**, 4 kiểu đồng hồ, độ đậm, bảng màu, Custom Font (`.ttf`/`.otf`), bảng công cụ thu gọn bằng nút `<` / `>`.

---

## 2. Cấu trúc Source Code

```text
app/src/main/
├── AndroidManifest.xml                  # Khai báo DexApp, HOME launcher, DexAccessibilityService, OverlayTaskbarService, BootCompletedReceiver, ShizukuProvider & <queries> Icon Pack
├── aidl/com/example/dexlauncher/
│   └── IShizukuService.aidl             # AIDL UserService thực thi shell qua Shizuku
├── res/
│   ├── values/strings.xml & themes.xml  # Tên kênh thông báo overlay & theme nền đen chống nháy trắng
│   └── xml/accessibility_config.xml     # Cấu hình AccessibilityService (typeWindowStateChanged | typeWindowsChanged)
└── java/com/example/dexlauncher/
    ├── DexApp.kt                        # Application giữ DexViewModel dùng chung, init ShizukuBridge & BroadcastReceiver
    ├── MainActivity.kt                  # Edge-to-Edge ẩn thanh trạng thái thật, AppWidgetHost, CustomIconPickerDialog, đồng bộ Shizuku & Overlay Service
    ├── DexViewModel.kt                  # State & SharedPreferences (JSON với debounce 400ms + flushSave), Icon Pack & ngoại lệ Overlay
    ├── DexAccessibilityService.kt       # Taskbar Tầng 1 (TYPE_ACCESSIBILITY_OVERLAY), trạng thái ComponentName, fallback Shizuku keyevent
    ├── OverlayTaskbarService.kt         # Taskbar Tầng 2 (Foreground specialUse + TYPE_APPLICATION_OVERLAY + UsageStatsManager polling)
    ├── BootCompletedReceiver.kt         # Khởi động lại OverlayTaskbarService khi reboot / cập nhật app
    ├── ShizukuBridge.kt                 # Quản lý trạng thái, xin quyền & bind ShizukuUserService, autoEnableAccessibility()
    ├── ShizukuUserService.kt            # Process Shizuku chạy lệnh shell (svc/cmd/settings/pm) trả __EXIT:<code>
    ├── IconPackHelper.kt                # Quét Icon Pack ADW/Nova/Apex/Go, parse appfilter.xml/drawable.xml, mask & cache đĩa
    ├── CustomIconHelper.kt              # Lưu PNG 192×192 cho icon tuỳ chỉnh từ Ảnh / Icon Pack / App khác
    ├── Models.kt                        # DeskItem (kèm per-icon scale), GridSpec (14×7), Ghost, freeCell(), isRegionFree()
    ├── InstalledApps.kt                 # Quét ứng dụng launcher cài trên máy + mục nội bộ DeX Settings
    ├── FreeformLauncher.kt              # Khởi chạy Open Android DeX (Freeform, Split, Fullscreen, Display đích)
    ├── WidgetHostHelper.kt              # Quét toàn bộ AppWidgetProviderInfo trên thiết bị & tính kích thước ô
    └── ui/
        ├── Primitives.kt                # QuickActionPopover, LoopingVideoWallpaper, DesktopWallpaper, LockWallpaper, AppTile
        ├── Desktop.kt                   # DesktopGrid (nhấn giữ +0.5x, kéo 4 góc widget, icon 24–128dp), WidgetPickerOverlay, AppPickerOverlay
        ├── AppDrawer.kt                 # Ngăn ứng dụng 8 cột, tìm kiếm, kéo icon ra Desktop & QuickActionPopover
        ├── Taskbar.kt                   # Taskbar 42dp dùng chung Launcher & Overlay, 3 nút góc >=40dp, nút thu gọn ⌄
        ├── TaskbarOverlayHost.kt        # Giao diện Taskbar overlay dùng chung (tay nắm 6dp, vuốt xuống ẩn, scrim Drawer/QuickPanel)
        ├── QuickPanel.kt                # Quick Panel đồng bộ Android + NetworkCallback + lệnh trực tiếp Shizuku
        ├── CustomIconPickerDialog.kt    # Hộp thoại đổi icon 3 nguồn (Gói icon / Từ ứng dụng / Ảnh thư viện)
        ├── Lock.kt                      # Màn hình khóa chạm mở ngay & LockEdit WYSIWYG (10%–3000%, Custom Font)
        └── SettingsWindow.kt            # Cửa sổ Cài đặt DeX (Icon Packs, Overlay & app ngoại lệ, Shizuku & Quyền 3 trạng thái)
```

---

## 3. Quyền hệ thống & Thao tác người dùng cần cấp

Mở **Cài đặt DeX → Bật / Cấp quyền hệ thống**:
1. **Shizuku (khuyến nghị nếu muốn điều khiển Wi-Fi/BT/Data tại chỗ & Tự bật Trợ năng)**: Cài đặt và khởi động app **Shizuku**, sau đó cấp quyền trong mục **Shizuku** của Cài đặt DeX.
2. **Dịch vụ Trợ năng (Taskbar Tầng 1 & Đa nhiệm/Quay lại)**: Bật trực tiếp trong Cài đặt Android → Trợ năng (hoặc bấm **"Tự bật Dịch vụ Trợ năng"** qua Shizuku). Trên Android 13+, nếu bị khoá xám với APK ngoài, vào *Thông tin ứng dụng → `⋮` → Cho phép cài đặt bị hạn chế*.
3. **Hiển thị trên ứng dụng khác (`SYSTEM_ALERT_WINDOW`) + Usage Access + Quyền Thông báo (`POST_NOTIFICATIONS`)**: Bắt buộc nếu bật **Taskbar nổi Tầng 2** (không dùng Trợ năng) và để đọc danh sách app mở gần đây.
4. **Ghi cài đặt hệ thống (`WRITE_SETTINGS`) & Không làm phiền (`ACCESS_NOTIFICATION_POLICY`)**: Để chỉnh trực tiếp thanh Độ sáng, Tự xoay màn hình, DND và Chế độ Im lặng trong Quick Panel.
5. **Tùy chọn nhà phát triển**: Bật *Enable freeform windows* để Android hỗ trợ mở app dạng cửa sổ nổi đa nhiệm mượt nhất.

---

## 4. Tổng hợp toàn bộ yêu cầu & Trạng thái thực hiện

### ✅ Đã hoàn thành
- [x] Kiến trúc **ViewModel cấp Application (`DexApp`)** đồng bộ MainActivity & các Overlay Service.
- [x] Khởi chạy app kiểu **Open Android DeX** (`Freeform`, `Fullscreen`, `Split Left/Right`, chọn màn hình đích `DisplayManager`).
- [x] Ẩn thanh trạng thái thật trong Launcher (`WindowInsetsControllerCompat` + `SHORT_EDGES`), giữ thao tác vuốt mép trên mở Quick Panel.
- [x] **Khắc phục triệt để phát hiện Dịch vụ Trợ năng**: bind `instance` + `ComponentName.unflattenFromString` (3 trạng thái), nút Home dùng `ACTION_MAIN` `CATEGORY_HOME` độc lập, Back/Recents fallback Shizuku `input keyevent`, nút Tự bật Trợ năng qua Shizuku.
- [x] **Taskbar Overlay toàn hệ thống 2 tầng**: Tầng 1 (`DexAccessibilityService`) + Tầng 2 (`OverlayTaskbarService` Foreground `specialUse` + `UsageStatsManager`), tự ẩn sau N giây, nút thu gọn `⌄` / vuốt xuống thành tay nắm 6dp, danh sách app ngoại lệ & khởi động lại sau reboot.
- [x] **Quick Panel tích hợp Shizuku + `NetworkCallback`**: bật/tắt trực tiếp Wi-Fi, Bluetooth, Dữ liệu di động, Chế độ máy bay, Vị trí, NFC, Hotspot, Tiết kiệm pin, Chế độ tối, DND, Tự xoay (fallback về Android Panel/Settings khi chưa có Shizuku), tile `Taskbar nổi`, đồng bộ thanh Âm lượng / Độ sáng / Đèn pin + chỉnh sửa kéo-thả.
- [x] **Hỗ trợ đầy đủ Icon Pack + Đổi icon 3 nguồn** (Icon Pack ADW/Nova/Apex/Go với mask & cache đĩa, Sao chép từ app khác, Ảnh thư viện 192×192 PNG).
- [x] Nhấn giữ app/widget phóng to +0.5x (`1.5f`), kéo di chuyển, kéo 4 góc Widget trực tiếp trên lưới `14×7`, kho Widget toàn thiết bị (`AppWidgetHost`).
- [x] Màn hình khóa chạm mở ngay tức thì, tự khóa khi tắt màn hình (`ACTION_SCREEN_OFF`), đồng bộ Video nền MP4 lặp lại & Trình sửa đồng hồ WYSIWYG (**10%–3000%**, Custom Font).

### 🟡 Phụ thuộc quyền / giới hạn Android
- [~] **Bật/tắt Wi-Fi, Bluetooth, Dữ liệu di động ngay trong Quick Panel**: Yêu cầu người dùng cài và cấp quyền **Shizuku** (do giới hạn bảo mật Android 10+ đối với app thường); nếu không có Shizuku, Quick Panel tự mở bảng Settings/Panel chuẩn của Android.
- [~] **Freeform qua Shizuku**: Cần bật *Enable freeform windows* trong Developer Options của máy.

### ⬜ Chưa làm
- [ ] Gom nhiều ứng dụng thành **Thư mục (Folder)** trên Desktop hoặc App Drawer.
- [ ] Hỗ trợ **nhiều trang Desktop** (vuốt ngang chuyển trang) ngoài lưới đơn 14×7.
