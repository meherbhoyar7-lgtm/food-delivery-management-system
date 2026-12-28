import { BrowserRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Toaster } from 'sonner';
import { AuthProvider } from './context/AuthContext';
import { CartProvider } from './context/CartContext';
import { LocationProvider } from './context/LocationContext';
import { CustomerLayout } from './layouts/CustomerLayout';
import { HomePage } from './pages/HomePage';
import { NotFoundPage } from './pages/NotFoundPage';
import { UnauthorizedPage } from './pages/UnauthorizedPage';
import { AdminDashboardPage } from './pages/admin/AdminDashboardPage';
import { LoginPage } from './pages/auth/LoginPage';
import { RegisterPage } from './pages/auth/RegisterPage';
import { CustomerProfilePage } from './pages/customer/CustomerProfilePage';
import { RestaurantDetailPage } from './pages/customer/RestaurantDetailPage';
import { DeliveryDashboardPage } from './pages/delivery/DeliveryDashboardPage';
import { RestaurantDashboardPage } from './pages/restaurant/RestaurantDashboardPage';
import { ProtectedRoute } from './routes/ProtectedRoute';
import { PublicOnlyRoute } from './routes/PublicOnlyRoute';
import { RoleGuard } from './routes/RoleGuard';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      refetchOnWindowFocus: false,
    },
  },
});

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <LocationProvider>
          <CartProvider>
            <BrowserRouter>
              <Routes>
                {/* Customer & Public Storefront */}
                <Route element={<CustomerLayout />}>
                  <Route path="/" element={<HomePage />} />
                  <Route path="/restaurants/:id" element={<RestaurantDetailPage />} />

                  <Route element={<PublicOnlyRoute />}>
                    <Route path="/login" element={<LoginPage />} />
                    <Route path="/register" element={<RegisterPage />} />
                  </Route>

                  <Route element={<ProtectedRoute />}>
                    <Route path="/profile" element={<CustomerProfilePage />} />
                  </Route>

                  <Route path="/unauthorized" element={<UnauthorizedPage />} />
                  <Route path="*" element={<NotFoundPage />} />
                </Route>

                {/* Role-Protected Portals */}
                <Route element={<RoleGuard allowedRoles={['RESTAURANT']} />}>
                  <Route path="/restaurant" element={<RestaurantDashboardPage />} />
                </Route>

                <Route element={<RoleGuard allowedRoles={['DELIVERY_PARTNER']} />}>
                  <Route path="/delivery" element={<DeliveryDashboardPage />} />
                </Route>

                <Route element={<RoleGuard allowedRoles={['ADMIN']} />}>
                  <Route path="/admin" element={<AdminDashboardPage />} />
                </Route>
              </Routes>
            </BrowserRouter>
            <Toaster position="top-right" richColors closeButton />
          </CartProvider>
        </LocationProvider>
      </AuthProvider>
    </QueryClientProvider>
  );
}

export default App;
