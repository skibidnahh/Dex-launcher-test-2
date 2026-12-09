# DeX Launcher (Jetpack Compose)

Bản chuyển từ trang HTML mô phỏng sang Kotlin/Compose. Mỗi thành phần nằm trong 1 hàm riêng, copy dán vào dự án khác là chạy.

## Cách chạy
1. Android Studio → New Project → *Empty Activity* (Compose), package `com.example.dexlauncher`.
2. Chép thư mục `app/src/main/java/...` đè vào dự án, thay `AndroidManifest.xml`, gộp `dependencies` từ `app/build.gradle.kts`.
3. Chạy trên máy tính bảng (hoặc emulator Tablet 1280x800). Muốn dùng làm launcher: nhấn nút Home → chọn "DeX Launcher" → Always.

## Mỗi thứ 1 cái (copy riêng)
| Muốn | Chép hàm | File |
|---|---|---|
| Công tắc bật/tắt | `DexToggle(checked, onChange)` | ui/Primitives.kt |
| Công tắc kéo qua lại | `DragSwitch(checked, onChange, "DeX")` | ui/Primitives.kt |
| Icon app thật | `AppTile(app)` / `AppIconCell(app)` | ui/Primitives.kt |
| Desktop kéo thả + lưới vô hình | `DesktopGrid(vm, ghost, ...)` + `freeCell()` (Models.kt) | ui/Desktop.kt |
| Widget lịch / thời tiết | `CalendarWidget()` / `WeatherWidget()` | ui/Desktop.kt |
| App drawer kéo icon ra desktop | `AppDrawer(vm, ...)` | ui/AppDrawer.kt |
| Quick panel + DeX on/off | `QuickPanel(vm, ...)` | ui/QuickPanel.kt |
| Khoá màn hình giữ 5 giây | `LockScreen(vm)` | ui/Lock.kt |
| Chỉnh đồng hồ khoá | `LockEdit(vm)` | ui/Lock.kt |
| Cửa sổ Settings 5 trang con | `SettingsWindow(vm, ...)` | ui/SettingsWindow.kt |
| Taskbar | `Taskbar(vm, ...)` | ui/Taskbar.kt |

## Chỉnh nhanh
- Kích thước lưới: `GridSpec.COLS / ROWS` (Models.kt). Ô được chia theo kích thước màn hình nên tự co giãn.
- Thêm công tắc mới: thêm key vào `defFlags` (DexViewModel.kt) rồi dùng `ToggleRow(vm, "Tên", "key")`.
- Mọi trạng thái (vị trí item, công tắc, thanh trượt) tự lưu vào SharedPreferences dạng JSON.

## Chưa có (làm tiếp)
- Widget hệ thống thật (AppWidgetHost), Wallpapers picker, đổi nền thật, cửa sổ app dạng floating.
- Chưa build thử trên máy thật ở bản này: nếu Android Studio báo lỗi import/phiên bản, gửi log cho mình.
