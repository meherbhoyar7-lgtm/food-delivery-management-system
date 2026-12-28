import { Link, Outlet } from 'react-router-dom';
import { UtensilsCrossed } from 'lucide-react';
import { CartDrawer } from '../components/cart/CartDrawer';
import { CustomerNavbar } from '../components/layout/CustomerNavbar';

export function CustomerLayout() {
  return (
    <div className="flex min-h-screen flex-col bg-[#FAF8F4]">
      <CustomerNavbar />
      <main className="flex-1">
        <Outlet />
      </main>
      <CartDrawer />
      <footer className="border-t border-[#EAE6DF] bg-white">
        <div className="mx-auto flex max-w-7xl flex-col items-center justify-between gap-4 px-4 py-8 text-sm text-[#64748B] sm:flex-row sm:px-6 lg:px-8">
          <div className="flex items-center gap-2.5">
            <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-[#F45B27] text-white">
              <UtensilsCrossed className="h-4 w-4" />
            </span>
            <div>
              <span className="font-display font-bold text-[#1C1E24]">CraveRoute</span>
              <p className="text-xs text-[#64748B]">Good food. Great moods. Delivered.</p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-6 text-xs font-medium">
            <Link to="/" className="hover:text-[#1C1E24]">
              Explore Kitchens
            </Link>
            <Link to="/login" className="hover:text-[#1C1E24]">
              Sign In
            </Link>
            <Link to="/register" className="hover:text-[#1C1E24]">
              Create Account
            </Link>
            <Link to="/profile" className="hover:text-[#1C1E24]">
              My Account
            </Link>
          </div>
        </div>
      </footer>
    </div>
  );
}