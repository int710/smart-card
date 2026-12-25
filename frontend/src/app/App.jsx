import { lazy, Suspense } from "react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import KioskPage from "../features/kiosk/pages/KioskPage";

const AdminPage = lazy(() => import("../features/admin/pages/AdminPage"));
const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 5_000,
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
});

export default function App() {
  const Page = window.location.pathname.startsWith("/admin")
    ? AdminPage
    : KioskPage;
  return (
    <QueryClientProvider client={queryClient}>
      <Suspense fallback={<p role="status">Đang tải giao diện…</p>}>
        <Page />
      </Suspense>
    </QueryClientProvider>
  );
}
