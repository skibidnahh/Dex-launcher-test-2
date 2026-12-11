# DeX Launcher (Jetpack Compose)

**DeX Launcher** là trình khởi chạy (Android Home Launcher) viết hoàn toàn bằng **Kotlin + Jetpack Compose (Material 3)**, mang lại trải nghiệm máy tính để bàn kiểu **Samsung DeX / One UI** kết hợp cơ chế khởi chạy cửa sổ nổi (Freeform) từ dự án mã nguồn mở **Open Android DeX**, hỗ trợ chuyển đổi linh hoạt giữa chế độ **DeX Desktop** và **Tablet Mode**.

---

## 1. Công dụng & Tính năng chính

### 🖥️ Màn hình Desktop 14×7 & Cử chỉ kéo thả thống nhất
- **Lưới vô hình 14×7 (`GridSpec`)**: Tự động tính kích thước ô theo màn hình và hút icon/widget vào ô trống gần nhất (`freeCell`), có khung nét đứt xem trước vị trí rơi.
- **Nhấn giữ phóng to +0.5x (`1.5f`) trước khi kéo (App & Widget)**:
  - Nhấn giữ (~360ms) vào ứng dụng hoặc widget để phóng to gấp **1.5 lần** kèm bóng nổi và hiện menu **Thao tác nhanh (`QuickActionPopover`)** ngay bên cạnh.
  - Khi vẫn đang giữ ngón tay: kéo để di chuyển item trên lưới; thả ra ở vị trí mới sẽ tự động gắn vào ô trống gần nhất và ẩn menu. Kéo icon app xuống sát cạnh đáy Taskbar để gỡ khỏi Desktop.
  - Nếu giữ rồi thả tại chỗ (không di chuyển): giữ nguyên menu thao tác nhanh để chọn hành động; chạm ra ngoài để ẩn.
- **Nhấn giữ vào chỗ trống trên Desktop**: Hiện menu thao tác nhanh gồm:
  - **Thêm ứng dụng (Icon)** (chọn từ danh sách app cài trên máy).
  - **Thêm widget** (mở kho toàn bộ widget trên thiết bị).
  - **Đổi hình nền (Ảnh / Video)**.
  - **Cài đặt Samsung DeX**.

### 🧩 Kho Widget toàn thiết bị (`AppWidgetHost`) & Widget tích hợp
- **Hỗ trợ mọi Widget Android thật**: Quét toàn bộ widget của hệ thống và các ứng dụng bên thứ 3 đã cài trên điện thoại (`AppWidgetManager`), gom nhóm theo từng ứng dụng kèm icon app, ảnh xem trước (`loadPreviewImage`), kích thước ô (`W × H`) và thanh tìm kiếm nhanh.
- **Tích hợp đầy đủ vòng đời Android Widget**:
  - Hỗ trợ hộp thoại cấp quyền gắn widget (`ACTION_APPWIDGET_BIND`) và màn hình cấu hình riêng của widget (`ACTION_APPWIDGET_CONFIGURE`).
  - Cho phép chạm/cuộn trực tiếp nội dung bên trong widget thật; nhấn giữ để phóng to, di chuyển, thay đổi kích thước ngang/dọc (`±1` ô) hoặc gỡ bỏ sạch sẽ (`deleteAppWidgetId`).
- **2 Widget tích hợp sẵn của DeX**: *Widget Lịch* và *Widget Thời tiết & Đồng hồ* thiết kế co giãn tự động (`BoxWithConstraints`), không bị cắt chữ hay chồng đè.

### 🪟 Chế độ Cửa sổ nổi (`Open Android DeX` Freeform)
- Mở bất kỳ ứng dụng thật nào dưới dạng **Cửa sổ nổi (Freeform)** (`ActivityOptions.setLaunchBounds` + `setLaunchWindowingMode(5)`), **Toàn màn hình**, **Chia đôi Trái / Phải**, hoặc mở trên **màn hình ngoài** (`DisplayManager`) với vị trí xếp tầng tự động (`cascadeIndex`).
- Tùy chọn bật/tắt mặc định chế độ tự mở cửa sổ nổi trong *Cài đặt DeX → Cửa sổ nổi & Màn hình*.

### 📦 App Drawer & Taskbar ứng dụng thật
- **App Drawer**: Lưới 8 cột hiển thị toàn bộ ứng dụng thật trên thiết bị kèm thanh tìm kiếm nhanh. Nhấn giữ rồi kéo để thả icon trực tiếp ra Desktop; nhấn giữ tại chỗ để mở `QuickActionPopover` (Mở Freeform/Toàn màn, Ghim Taskbar, Ghim Desktop, Thông tin app, Ẩn app).
- **Taskbar (42dp)**: Hiển thị các ứng dụng thật đã ghim, ứng dụng mở gần đây (qua `UsageStatsManager`), cụm điều hướng (Recents / Home / Back), và khay trạng thái thời gian thực (Pin, Âm lượng, Wi-Fi, Giờ/Ngày). Hỗ trợ *Tự động ẩn* và *Khóa Taskbar*.

### 🎛️ Quick Panel tùy biến & Vuốt từ cạnh trên
- **Vuốt từ cạnh trên màn hình xuống** (hoạt động ở cả chế độ DeX và Tablet) hoặc chạm khay hệ thống ở góc phải Taskbar để mở Quick Panel; vuốt tay cầm để đóng.
- **Xử lý Wi-Fi & Bluetooth ngay trong bảng**: Bấm Wi-Fi / Bluetooth bật tắt trực tiếp trong panel mà không tự động đá văng sang màn hình Cài đặt Samsung (chỉ mở khi bấm nút *Cài đặt* nhỏ bên trong).
- **Giữ 5 giây trên Quick Panel** (hoặc bấm biểu tượng bút) để vào **Chế độ chỉnh sửa**: thêm/gỡ nút bật nhanh (`Vibrate`, `Mobile data`, `Dark mode`, `Screen recorder`, `Mirroring`, `Lock`, `Auto rotate`, `Freeform`, `DeX Settings`, `Flashlight`, `DND`, `Power saving`), đổi thứ tự bằng `<` `>`, và bật/tắt hiển thị thanh Âm lượng, Media output, công tắc kéo DeX ↔ Tablet.

### 🔒 Màn hình khóa One UI, Kéo giãn 4 góc, Custom Font & Video nền lặp lại
- **Màn hình khóa**: Chạm để mở khóa vào Desktop; **nhấn giữ 5 giây ở bất kỳ đâu** (có vòng đếm ngược mờ góc trên trái) để vào trình chỉnh sửa đồng hồ (`LockEdit`).
- **Chỉnh sửa đồng hồ (`LockEdit`)**: Kéo di chuyển đồng hồ (tự bắt dính tâm ngang), **kéo giãn đủ 4 góc**, chọn 4 kiểu đồng hồ, thanh trượt độ đậm (`Thin..Bold`), bảng màu, bật/tắt ngày & thời tiết, và **tùy chọn thứ 4 `+` để nạp file Custom Font (`.ttf` / `.otf`)** từ bộ nhớ thiết bị.
- **Hình nền Ảnh & Video MP4 phát lặp lại vô hạn**: Chọn **Ảnh tĩnh**, **Video MP4 phát lặp lại liên tục tắt tiếng** (`LoopingVideoWallpaper` dùng `TextureView` + `MediaPlayer`), hoặc các mẫu Gradient có sẵn cho cả **Desktop** và **Màn hình khóa**.

### ⚙️ Cửa sổ Samsung DeX & Launcher Settings
- Giao diện cửa sổ nổi gọn sạch, hỗ trợ phóng to/thu nhỏ cửa sổ và đầy đủ các trang cài đặt:
  - *Cửa sổ nổi & Màn hình* (Freeform & chọn màn hình đích), *Wallpaper (Ảnh & Video nền)*, *Hiển thị* (Cỡ chữ, Screen zoom, Độ phân giải, Timeout), *Taskbar* (Ghim, Gần đây, Tự ẩn, Khóa thanh), *Màn hình chính* (Cỡ icon, Hiện tên, App đang ẩn, Đặt lại bố cục), *Màn hình chờ & Đồng hồ*, *Bàn phím & Chuột*, *Bật / Cấp quyền hệ thống* (Overlay, Usage Access, Write Settings, Battery Optimization, Đặt làm Launcher mặc định), *Hướng dẫn* & *Giới thiệu*.

---

## 2. Cấu trúc Source Code

```text
app/src/main/
├── AndroidManifest.xml                  # Khai báo HOME launcher, quyền hệ thống & <queries> quét app/widget
└── java/com/example/dexlauncher/
    ├── MainActivity.kt                  # Vòng đời AppWidgetHost, xin quyền bind/configure widget, vuốt mở QuickPanel, điều hướng 3 màn (LOCK/EDIT/DESKTOP)
    ├── DexViewModel.kt                  # StateFlow/Compose state & lưu SharedPreferences (JSON): bố cục 14x7, pinned taskbar, app ẩn, quick tiles, wallpaper, clock
    ├── Models.kt                        # DeskItem, GridSpec (14x7), Ghost, thuật toán tìm ô trống freeCell()
    ├── InstalledApps.kt                 # Quét ứng dụng launcher thật cài trên máy + mục nội bộ DeX Settings
    ├── FreeformLauncher.kt              # Khởi chạy app kiểu Open Android DeX (Freeform, Split Left/Right, Fullscreen, Display đích) & đọc pin/Wi-Fi/gần đây
    ├── WidgetHostHelper.kt              # Quét toàn bộ AppWidgetProviderInfo trên thiết bị, nhóm theo app, load preview & tính kích thước ô
    └── ui/
        ├── Primitives.kt                # QuickActionPopover, LoopingVideoWallpaper, DesktopWallpaper, LockWallpaper, DexToggle, DragSwitch, AppTile
        ├── Desktop.kt                   # DesktopGrid (nhấn giữ +0.5x & kéo, menu chỗ trống), AndroidAppWidgetTile, WidgetPickerOverlay, AppPickerOverlay, CalendarWidget, WeatherWidget
        ├── AppDrawer.kt                 # Ngăn ứng dụng 8 cột, tìm kiếm, kéo icon ra Desktop & QuickActionPopover
        ├── Taskbar.kt                   # Thanh Taskbar 42dp, pinned/recent apps, QuickActionPopover, system tray & TabletStatusBar
        ├── QuickPanel.kt                # Quick Panel kéo đóng, xử lý Wi-Fi/BT nội bộ, giữ 5s vào Chế độ chỉnh sửa nút & thành phần
        ├── Lock.kt                      # Màn hình khóa giữ 5s & LockEdit (kéo giãn 4 góc, 4 kiểu đồng hồ, Custom Font .ttf/.otf, chọn ảnh/video nền)
        └── SettingsWindow.kt            # Cửa sổ Samsung DeX Settings với đầy đủ trang cài đặt & kiểm tra cấp quyền trực tiếp
```

---

## 3. Cách cài đặt & sử dụng

1. Mở project trong **Android Studio** (SDK 35, minSdk 26) hoặc build APK từ project hiện tại.
2. Cài đặt lên điện thoại/máy tính bảng Android (khuyến nghị màn hình ngang hoặc bật xoay ngang).
3. Để trải nghiệm trọn vẹn:
   - Đặt làm Launcher mặc định: vào **Cài đặt DeX → Bật / Cấp quyền → Đặt làm Trình khởi chạy mặc định**.
   - Bật cửa sổ nổi đa nhiệm: vào **Developer Options** trên máy và bật *Enable freeform windows* (hoặc *Force activities to be resizeable*).
   - Cấp quyền **Usage Access** nếu muốn hiện ứng dụng mở gần đây trên Taskbar.

---

## 4. Tổng hợp toàn bộ yêu cầu & Trạng thái thực hiện

Danh sách dưới đây tổng hợp toàn bộ tính năng và chỉnh sửa bạn đã yêu cầu xuyên suốt quá trình phát triển ứng dụng:

### ✅ Đã hoàn thành
- [x] Chuyển giao diện mô phỏng HTML kéo/thả ngăn ứng dụng & sắp xếp lưới desktop sang ứng dụng Android gốc bằng **Kotlin & Jetpack Compose**.
- [x] Tận dụng cơ chế mở app cửa sổ nổi từ **Open Android DeX** (`Freeform`, `Fullscreen`, `Split Left/Right`, chọn màn hình đích `DisplayManager`).
- [x] Thiết kế giao diện tổng thể theo phong cách **Samsung One UI / Samsung DeX** (Desktop lưới vô hình 14×7, Taskbar, Quick Panel, Màn hình khóa & Cửa sổ Settings).
- [x] Loại bỏ dòng chữ nhắc khi nhấn giữ trên màn hình chờ gây vướng; chỉ giữ vòng đếm ngược mờ góc trên trái và **giữ đủ 5 giây** ở bất kỳ đâu để vào chế độ chỉnh sửa đồng hồ.
- [x] Chỉnh sửa đồng hồ màn hình khóa: hỗ trợ **kéo giãn đủ 4 góc**, kéo di chuyển căn tâm, 4 kiểu đồng hồ, chỉnh độ đậm/màu, bật tắt thời tiết/ngày.
- [x] Thêm tùy chọn thứ 4 ở mục Font để chọn **Custom Font** từ file `.ttf` / `.otf` trong máy.
- [x] Hoàn thiện đầy đủ các mục chức năng trong **DeX Settings** thay cho bản prototype (quản lý Cửa sổ nổi, Hình nền, Taskbar, Màn hình chính, App ẩn, Quyền hệ thống, Đặt lại bố cục).
- [x] Thay các icon minh họa ở Taskbar thành **ứng dụng thật đã cài trên máy** (app đã ghim & app mở gần đây).
- [x] Sửa lỗi **bấm Wi-Fi trên Quick Panel** bị mở nhầm sang Cài đặt Wi-Fi hệ thống Samsung → xử lý bật/tắt ngay trong giao diện Quick Panel.
- [x] Sửa giao diện **Settings Window** (Ảnh 8218): bỏ nút `<` và dòng tiêu đề bị lặp ở đầu cửa sổ, rút gọn nhãn để không bị cắt chữ bên phải.
- [x] Sửa bố cục **Widget Lịch và Thời tiết** (Ảnh 8219): co giãn responsive, không còn bị cắt số ngày hay đè icon lên chữ/giờ.
- [x] Thay toàn bộ menu `AlertDialog` cũ (Ảnh 8220) sang **Quick Action Popover** nổi gọn đẹp (giống Ảnh 8221) trên Desktop, Taskbar và App Drawer.
- [x] Đồng bộ cử chỉ **nhấn giữ phóng to +0.5x (`1.5f`)** cho **cả App và Widget**: chỉ khi đang giữ mới kéo di chuyển được; lúc giữ hiện thao tác nhanh bên cạnh; thả sau khi di chuyển thì đóng menu; giữ rồi thả tại chỗ thì giữ nguyên menu để bấm (bấm ra ngoài để ẩn).
- [x] Khôi phục hỗ trợ **hình nền Video (MP4) phát lặp lại liên tục** (tắt tiếng) cho cả Màn hình chính (Desktop) và Màn hình khóa.
- [x] Sửa thao tác **vuốt/kéo từ cạnh trên màn hình xuống** để mở Quick Panel (trên cả chế độ DeX và Tablet) + tay cầm vuốt để đóng.
- [x] Thêm tính năng **giữ 5 giây trên Quick Panel để vào chế độ chỉnh sửa** (thêm/xóa/đổi thứ tự nút nhanh, bật/tắt thanh Âm lượng, Media output, công tắc DeX).
- [x] Nhấn giữ **chỗ trống trên Desktop** hiện menu cho phép thêm ứng dụng (Icon) và gộp thành **1 nút `"Thêm widget"`** mở danh sách **toàn bộ widget thật trên điện thoại** (`AppWidgetHost`) từ mọi ứng dụng, hỗ trợ thêm, tương tác bên trong, đổi kích thước (`±1` ô) và gỡ widget.

### 🟡 Đang hoàn thiện / Phụ thuộc quyền hệ thống
- [~] **Tự ép Freeform không cần thao tác tay qua Shizuku**: Hiện đã nhận diện trạng thái cài đặt Shizuku trong Settings và dùng API Android chuẩn (`ActivityOptions`); chưa nhúng trực tiếp Shizuku Binder/Shell service để tự kích hoạt các flag hệ thống nếu thiết bị tắt Developer Options.
- [~] **Một số nút phụ trên Quick Panel** (`Mobile data`, `Screen recorder`, `Mirroring`, `Flashlight`, `Do Not Disturb`, `Power saving`): Đã hỗ trợ thêm/xóa/sắp xếp và lưu trạng thái bật/tắt trong giao diện launcher, chưa kết nối tới API phần cứng hệ thống sâu (`CameraManager`, `MediaProjection`, `NotificationManager`...).
- [~] **Widget Thời tiết mặc định tích hợp sẵn (`WeatherWidget`)**: Đang hiển thị mẫu minh họa tĩnh (`28°`); nếu muốn thời tiết thật theo vị trí, bạn có thể thêm widget từ ứng dụng Thời tiết trên máy thông qua mục **Thêm widget**.

### ⬜ Chưa làm
- [ ] Kéo thả trực tiếp 4 cạnh/góc của widget ngay trên màn hình Desktop để resize bằng ngón tay (hiện thay đổi kích thước theo từng bước `±1` ô thông qua menu thao tác nhanh khi giữ widget).
- [ ] Kéo thả trực tiếp các nút trong Chế độ chỉnh sửa Quick Panel để sắp xếp vị trí (hiện đổi vị trí bằng nút mũi tên `<` `>`).
- [ ] Gom nhiều ứng dụng thành **Thư mục (Folder)** trên Desktop hoặc App Drawer.
- [ ] Hỗ trợ **nhiều trang Desktop** (vuốt ngang chuyển trang) ngoài lưới đơn 14×7 hiện tại.
