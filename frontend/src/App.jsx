import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import WakeNotice from './components/WakeNotice';
import { AuthProvider } from './features/auth/AuthContext';
import ProtectedRoute from './components/ProtectedRoute';
import { CAN_SELL, PLATFORM_ADMIN } from './utils/roles';
import LandingPage from './pages/LandingPage';
import LoginPage from './features/auth/LoginPage';
import RegisterPage from './features/auth/RegisterPage';
import DashboardPage from './pages/DashboardPage';
import FarmsPage from './pages/FarmsPage';
import CropsLivestockPage from './pages/CropsLivestockPage';
import InventoryPage from './pages/InventoryPage';
import FinancePage from './pages/FinancePage';
import MarketplacePage from './pages/MarketplacePage';
import OrdersPage from './pages/OrdersPage';
import DisputesPage from './pages/DisputesPage';

function Protected({ children }) {
  return <ProtectedRoute>{children}</ProtectedRoute>;
}

function SellersOnly({ children }) {
  return <ProtectedRoute roles={CAN_SELL}>{children}</ProtectedRoute>;
}

export default function App() {
  return (
    // Opt in to React Router v7 behaviour now; silences the v6 deprecation warnings.
    <BrowserRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
      <AuthProvider>
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />

          <Route path="/dashboard" element={<Protected><DashboardPage /></Protected>} />
          <Route path="/farms" element={<SellersOnly><FarmsPage /></SellersOnly>} />
          <Route path="/crops-livestock" element={<SellersOnly><CropsLivestockPage /></SellersOnly>} />
          <Route path="/inventory" element={<SellersOnly><InventoryPage /></SellersOnly>} />
          <Route path="/finance" element={<SellersOnly><FinancePage /></SellersOnly>} />
          <Route path="/marketplace" element={<Protected><MarketplacePage /></Protected>} />
          <Route path="/orders" element={<Protected><OrdersPage /></Protected>} />
          <Route
            path="/disputes"
            element={<ProtectedRoute roles={[PLATFORM_ADMIN]}><DisputesPage /></ProtectedRoute>}
          />

          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
        <WakeNotice />
      </AuthProvider>
    </BrowserRouter>
  );
}
