# DeX Launcher (Jetpack Compose)

**DeX Launcher** là trình khởi chạy (Android Home Launcher) viết bằng **Kotlin + Jetpack Compose (Material 3)**, mang lại trải nghiệm máy tính để bàn kiểu **Samsung DeX / One UI** kết hợp cơ chế khởi chạy cửa sổ nổi (Freeform) từ dự án mã nguồn mở **Open Android DeX**, hỗ trợ chuyển đổi linh hoạt giữa chế độ **DeX Desktop** và **Tablet Mode**.

---

## 1. Công dụng & Tính năng chính

### 🖥️ Màn hình Desktop 14×7, Widget 4 góc & Đổi icon tuỳ chỉnh
- **Lưới vô hình 14×7 (`GridSpec`)**: Tự động tính kích thước ô và hút icon/widget vào ô trống gần nhất (`freeCell`), có khung nét đứt xem trước vị trí rơi.
- **Nhấn giữ phóng to +0.5x (`1.5f`) & Thao tác nhanh**:
  - Nhấn giữ (~360ms) vào ứng dụng hoặc widget để phóng to **1.5 lần** kèm menu **Thao tác nhanh (`QuickActionPopover`)** ngay bên cạnh.
  - Khi vẫn đang giữ ngón tay: kéo để di chuyển trên lưới; thả ra ở vị trí mới sẽ tự động gắn vào ô trống gần nhất. Kéo icon app xuống sát đáy Taskbar để gỡ khỏi Desktop.
  - Nếu giữ rồi thả tại chỗ: giữ nguyên menu thao tác nhanh để chọn hành động; chạm ra ngoài để ẩn.
- **Kéo 4 góc Widget tự do trực tiếp trên lưới**: Khi chọn hoặc giữ bất kỳ widget nào, 4 tay cầm ở 4 góc hiển thị ngay trên Desktop để kéo giãn/thu gọn trực tiếp theo ô lưới `14×7`.
- **Tuỳ biến kích thước & ảnh Icon ứng dụng**:
  - Hỗ trợ chỉnh kích thước icon toàn cục từ **24dp – 128dp**, cỡ chữ nhãn Desktop (**8sp – 20sp**), Zoom Desktop, và phóng to/thu nhỏ từng icon riêng lẻ.
  - Đổi ảnh icon cho bất kỳ ứng dụng nào (crop tâm 192×192 PNG lưu nội bộ) ngay từ menu giữ icon trên Desktop / App Drawer / Taskbar hoặc trong Cài đặt.
- **Nhấn giữ chỗ trống trên Desktop**: Thêm ứng dụng (Icon), mở kho **Thêm widget toàn thiết bị (`AppWidgetHost`)**, Đổi hình nền (Ảnh / Video), hoặc mở Cài đặt Samsung DeX.

### 🧭 Thanh Taskbar toàn hệ thống (`DexAccessibilityService`)
- **Hiển thị xuyên suốt mọi ứng dụng khác**: Khi bật Dịch vụ Trợ năng, Taskbar (42dp) tự động nổi trên các app bên thứ 3 (`TYPE_ACCESSIBILITY_OVERLAY`) và tự ẩn khi quay lại Launcher hoặc khi màn hình khóa.
- **Mở App Drawer & Quick Panel ngay trên overlay**: Bấm Ngăn kéo hoặc Khay hệ thống khi đang ở app khác sẽ mở rộng lớp phủ có nền mờ để thao tác mà không mất ứng dụng đang dùng.
- **3 nút điều hướng góc trái (`|||`, `□`, `◁`) vùng chạm >= 40dp**: Thực thi thật **Đa nhiệm (`GLOBAL_ACTION_RECENTS`)**, **Trang chủ (Home)** và **Quay lại (`GLOBAL_ACTION_BACK`)**.

### 🎛️ Quick Panel đồng bộ Android thật & Chỉnh sửa kéo-thả
- **Đồng bộ thời gian thực qua Android API**: Đọc & chỉnh trực tiếp **Âm lượng Media / Chuông / Thông báo / Báo thức**, **Độ sáng màn hình & Tự động** (`WRITE_SETTINGS`), **Chế độ chuông (Âm thanh / Rung / Im lặng)**, **Đèn pin (`CameraManager`)**, **Tự xoay**, **Không làm phiền (DND)**, cùng trạng thái & bảng cài đặt nhanh của Wi-Fi, Bluetooth, Dữ liệu di động, Vị trí, NFC, Điểm phát sóng, Tiết kiệm pin, Chế độ tối, Cast, Quay màn hình.
- **Chế độ chỉnh sửa bằng nút Bút**: Bấm biểu tượng bút ở góc trên Quick Panel để **giữ & kéo-thả đổi vị trí các nút** (kèm `<` `>` dự phòng), thêm/gỡ nút, ẩn/hiện hoặc đảo thứ tự từng khối nội dung.

### 🔒 Màn hình khóa & Trình chỉnh sửa đồng hồ WYSIWYG (10%–3000%)
- **Mở khóa tức thì & Luôn khóa khi tắt màn hình**: Tắt màn hình (`ACTION_SCREEN_OFF`) tự động đưa launcher về màn hình khóa và tạm dừng Video nền để tiết kiệm pin; chạm bất kỳ đâu trên màn hình chờ để mở khóa ngay (có thể ẩn/hiện dòng gợi ý trong Cài đặt).
- **Trình sửa đồng hồ WYSIWYG (`LockEdit`)**: Mở từ *Cài đặt DeX → Màn hình chờ & Đồng hồ*; kéo đặt tự do mọi vị trí trên màn hình, **kéo 4 góc phóng to/thu nhỏ không giới hạn (10%–3000%)**, 4 kiểu đồng hồ, độ đậm, bảng màu, Custom Font (`.ttf` / `.otf`), và bảng công cụ thu gọn bằng nút `<` / `>`.

---

## 2. Cấu trúc Source Code

```text
app/src/main/
├── AndroidManifest.xml                  # Khai báo DexApp, HOME launcher, DexAccessibilityService & các quyền hệ thống
├── res/
│   ├── values/themes.xml                # Theme toàn màn hình nền đen thuần (tránh nháy trắng)
│   └── xml/accessibility_config.xml     # Cấu hình AccessibilityService cho Taskbar nổi
└── java/com/example/dexlauncher/
    ├── DexApp.kt                        # Application giữ DexViewModel dùng chung & Receiver Screen Off/On + Package Add/Remove
    ├── MainActivity.kt                  # Edge-to-Edge ẩn thanh trạng thái thật, AppWidgetHost, Pick ảnh icon, Hẹn giờ tự khoá
    ├── DexViewModel.kt                  # State & SharedPreferences (JSON với debounce 400ms + flushSave)
    ├── DexAccessibilityService.kt       # Taskbar TYPE_ACCESSIBILITY_OVERLAY toàn hệ thống + GLOBAL_ACTION_RECENTS/BACK
    ├── CustomIconHelper.kt              # Lưu/cache PNG 192×192 cho icon ứng dụng tuỳ chỉnh
    ├── Models.kt                        # DeskItem (kèm per-icon scale), GridSpec (14×7), Ghost, freeCell(), isRegionFree()
    ├── InstalledApps.kt                 # Quét ứng dụng launcher cài trên máy + mục nội bộ DeX Settings
    ├── FreeformLauncher.kt              # Khởi chạy Open Android DeX (Freeform, Split, Fullscreen, Display đích) & đọc telemetry thật
    ├── WidgetHostHelper.kt              # Quét toàn bộ AppWidgetProviderInfo trên thiết bị & tính kích thước ô
    └── ui/
        ├── Primitives.kt                # QuickActionPopover, LoopingVideoWallpaper (đồng bộ lifecycle), DesktopWallpaper, LockWallpaper, AppTile
        ├── Desktop.kt                   # DesktopGrid (nhấn giữ +0.5x, kéo 4 góc widget, icon 24–128dp), WidgetPickerOverlay, AppPickerOverlay
        ├── AppDrawer.kt                 # Ngăn ứng dụng 8 cột, tìm kiếm, kéo icon ra Desktop & QuickActionPopover
        ├── Taskbar.kt                   # Taskbar 42dp dùng chung Launcher & Overlay, 3 nút góc >=40dp, pinned/recent apps
        ├── QuickPanel.kt                # Quick Panel đồng bộ API hệ thống (Volume/Brightness/Torch/DND/Ringer) & chỉnh sửa kéo-thả
        ├── Lock.kt                      # Màn hình khóa chạm mở ngay & LockEdit WYSIWYG (10%–3000%, kéo 4 góc, Custom Font)
        └── SettingsWindow.kt            # Cửa sổ Cài đặt DeX (Quản lý widget, Icon tuỳ chỉnh, Quyền hệ thống, DeX/Tablet toggle)
```

---

## 3. Quyền hệ thống & Giới hạn nền tảng Android

Để các tính năng hệ thống hoạt động đầy đủ, mở **Cài đặt DeX → Bật / Cấp quyền hệ thống**:
1. **Dịch vụ Trợ năng (Accessibility Service)**: Cần bật cho Taskbar nổi xuyên suốt các app khác và nút Đa nhiệm (`|||`) / Quay lại (`◁`).
   - *Lưu ý Android 13+*: Nếu cài APK ngoài và nút Trợ năng bị khoá xám, hãy vào **Thông tin ứng dụng DeX Launcher → dấu `⋮` góc trên phải → Cho phép cài đặt bị hạn chế (Allow restricted settings)** rồi quay lại bật Trợ năng.
2. **Ghi cài đặt hệ thống (`WRITE_SETTINGS`)**: Cho phép chỉnh thanh Độ sáng, Độ sáng tự động và Tự xoay màn hình trực tiếp trong Quick Panel.
3. **Quyền Không làm phiền (`ACCESS_NOTIFICATION_POLICY`)**: Cho phép chuyển chế độ **Im lặng** và bật/tắt **Không làm phiền (DND)**.
4. **Truy cập dữ liệu sử dụng (`Usage Access`)**: Đọc các ứng dụng mở gần đây hiển thị lên Taskbar.
5. **Tùy chọn nhà phát triển**: Bật *Enable freeform windows* để Android hỗ trợ mở app dạng cửa sổ nổi đa nhiệm.

> **Giới hạn Android chuẩn (không root):** Launcher không thể ẩn thanh trạng thái (status bar) khi người dùng đang mở các ứng dụng khác (chỉ ẩn toàn diện trong giao diện của DeX Launcher), và các mục độ phân giải HDMI/bàn phím vật lý/tốc độ chuột hệ thống được đánh dấu *"Chưa hỗ trợ trên Android thường"*.

---

## 4. Tổng hợp toàn bộ yêu cầu & Trạng thái thực hiện

### ✅ Đã hoàn thành
- [x] Chuyển giao diện kéo/thả sang ứng dụng Android gốc bằng **Kotlin & Jetpack Compose** với **ViewModel cấp Application (`DexApp`)**.
- [x] Khởi chạy app kiểu **Open Android DeX** (`Freeform`, `Fullscreen`, `Split Left/Right`, chọn màn hình đích `DisplayManager`).
- [x] Ẩn thanh trạng thái thật trong Launcher (`WindowInsetsControllerCompat` + `SHORT_EDGES` cutout + nền đen thuần chống nháy trắng), bỏ thanh status bar giả, giữ thao tác vuốt mép trên mở Quick Panel.
- [x] **Taskbar Overlay toàn hệ thống (`DexAccessibilityService`)** nổi trên mọi app khác kèm App Drawer/Quick Panel trên overlay và 3 nút điều hướng góc >= 40dp hoạt động thật.
- [x] **Quick Panel đồng bộ API Android thật**: thanh âm lượng Media/Chuông/Thông báo/Báo thức, Độ sáng & Tự động, Đèn pin thật, Chuông/Rung/Im lặng, Tự xoay, DND, Wi-Fi/Bluetooth/Data/NFC/Hotspot/Tiết kiệm pin/Cast/Quay màn hình + chỉnh sửa **kéo-thả đổi vị trí nút** bằng nút bút.
- [x] Nhấn giữ app/widget phóng to +0.5x (`1.5f`), kéo di chuyển, hiện `QuickActionPopover`; **kéo giãn 4 góc Widget trực tiếp trên lưới 14×7** + trang **Quản lý widget**.
- [x] Tùy chỉnh cỡ icon Desktop (**24dp–128dp**), cỡ chữ nhãn (**8sp–20sp**), phóng to/thu nhỏ từng icon và **đổi ảnh icon cho từng app** (192px PNG) + trang **Biểu tượng tuỳ chỉnh**.
- [x] Kho toàn bộ Widget trên thiết bị (`AppWidgetHost`) kèm quyền bind/configure.
- [x] **Màn hình khóa chạm mở ngay tức thì** (bỏ giữ 5s), tự khóa khi tắt màn hình (`ACTION_SCREEN_OFF`), hỗ trợ ẩn/hiện dòng gợi ý và đồng bộ vòng đời **Video nền MP4 lặp lại**.
- [x] **Trình sửa đồng hồ WYSIWYG** mở từ Settings: giữ đúng tỷ lệ 1:1 với màn hình khóa, kéo 4 góc phóng to/thu nhỏ **10%–3000%**, Custom Font `.ttf`/`.otf`, thu gọn bảng công cụ `<` / `>`.

### 🟡 Phụ thuộc quyền / giới hạn Android
- [~] **Freeform qua Shizuku**: Đã nhận diện cài đặt Shizuku và dùng `ActivityOptions`; thiết bị cần bật *Enable freeform windows* trong Developer Options để mở cửa sổ nổi mượt nhất.
- [~] **Widget Thời tiết tích hợp sẵn (`WeatherWidget`)**: Hiển thị mẫu giao diện tĩnh kèm ghi chú rõ ràng; dùng kho **Thêm widget** để gắn widget thời tiết thật của máy.

### ⬜ Chưa làm
- [ ] Gom nhiều ứng dụng thành **Thư mục (Folder)** trên Desktop hoặc App Drawer.
- [ ] Hỗ trợ **nhiều trang Desktop** (vuốt ngang chuyển trang) ngoài lưới đơn 14×7.
