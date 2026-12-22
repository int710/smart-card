# Smart Locker React Frontend

Frontend React độc lập cho giao diện kiosk, sử dụng Vite và Tailwind CSS.

## Phát triển

```bash
npm install
npm run dev
```

Vite chạy tại `http://localhost:5173` và proxy `/api` tới Spring Boot tại `http://localhost:7816`. Có thể mở giao diện quản trị tại `http://localhost:5173/admin`.

## Build

```bash
npm run build
```

Khi frontend thay đổi, build và đồng bộ giao diện vào backend bằng:

```bash
npm run build:backend
```

Lệnh này build Vite rồi chạy `scripts/install-to-spring.mjs` để chép web vào static resources của Spring Boot. Sau đó chỉ cần chạy backend; không cần build frontend lại cho đến khi giao diện thay đổi.
