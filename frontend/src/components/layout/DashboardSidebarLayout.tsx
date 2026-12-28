import { useState, type ReactNode } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { LogOut, Menu, User as UserIcon, UtensilsCrossed, X } from 'lucide-react';
import { useAuth } from '../../hooks/useAuth';
import { getRoleDisplayLabel } from '../../utils/roleRouting';
import { Badge } from '../common/Badge';
import { Button } from '../common/Button';

export interface SidebarNavItem {
  id: string;
  label: string;
  icon: ReactNode;
  badgeText?: string;
}

interface DashboardSidebarLayoutProps {
  portalTitle: string;
  portalSubtitle: string;
  navItems: SidebarNavItem[];
  activeItemId: string;
  onSelectItem: (id: string) => void;
  children: ReactNode;
}

export function DashboardSidebarLayout({
  portalTitle,
  portalSubtitle,
  navItems,
  activeItemId,
  onSelectItem,
  children,
}: DashboardSidebarLayoutProps) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [sidebarOpen, setSidebarOpen] = useState(false);

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const renderNav = () => (
    <nav className="flex-1 space-y-1 px-3 py-4">
      {navItems.map((item) => {
        const isActive = item.id === activeItemId;
        return (
          <button
            key={item.id}
            type="button"
            onClick={() => {
              onSelectItem(item.id);
              setSidebarOpen(false);
            }}
            className={`flex w-full items-center justify-between rounded-xl px-3.5 py-2.5 text-sm font-medium transition cursor-pointer ${
              isActive
                ? 'bg-[#F45B27] text-white shadow-xs'
                : 'text-slate-300 hover:bg-white/8 hover:text-white'
            }`}
          >
            <span className="flex items-center gap-3">
              {item.icon}
              <span>{item.label}</span>
            </span>
            {item.badgeText ? (
              <span
                className={`rounded-full px-2 py-0.5 text-[10px] font-semibold ${
                  isActive ? 'bg-white/20 text-white' : 'bg-white/10 text-slate-300'
                }`}
              >
                {item.badgeText}
              </span>
            ) : null}
          </button>
        );
      })}
    </nav>
  );

  return (
    <div className="flex min-h-screen bg-[#FAF8F4]">
      {/* Desktop Sidebar */}
      <aside className="hidden w-72 shrink-0 flex-col bg-[#1C1E24] text-white lg:flex">
        <div className="flex h-16 items-center gap-3 border-b border-white/10 px-5">
          <Link to="/" className="flex items-center gap-2.5">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-[#F45B27] text-white">
              <UtensilsCrossed className="h-5 w-5" />
            </span>
            <div>
              <span className="block font-display text-base font-extrabold tracking-tight text-white">
                CraveRoute
              </span>
              <span className="block text-[11px] font-medium text-slate-400">{portalTitle}</span>
            </div>
          </Link>
        </div>

        <div className="border-b border-white/10 px-5 py-3">
          <p className="text-xs font-medium text-slate-400">{portalSubtitle}</p>
        </div>

        {renderNav()}

        <div className="space-y-3 border-t border-white/10 p-4">
          {user ? (
            <div className="flex items-center gap-3 rounded-xl bg-white/5 px-3 py-2.5">
              <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-[#F45B27]/20 text-[#F45B27]">
                <UserIcon className="h-4 w-4" />
              </div>
              <div className="min-w-0 flex-1">
                <p className="truncate text-sm font-semibold text-white">{user.fullName}</p>
                <p className="truncate text-xs text-slate-400">{getRoleDisplayLabel(user.role)}</p>
              </div>
            </div>
          ) : null}
          <Button
            variant="outline"
            fullWidth
            size="sm"
            leftIcon={<LogOut className="h-4 w-4" />}
            onClick={handleLogout}
            className="border-white/20 bg-transparent text-white hover:bg-white/10"
          >
            Sign Out
          </Button>
        </div>
      </aside>

      {/* Mobile Sidebar Drawer */}
      {sidebarOpen ? (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <div className="fixed inset-0 bg-black/50" onClick={() => setSidebarOpen(false)} />
          <aside className="relative z-10 flex w-72 flex-col bg-[#1C1E24] text-white shadow-xl">
            <div className="flex h-16 items-center justify-between border-b border-white/10 px-5">
              <span className="font-display text-base font-extrabold">{portalTitle}</span>
              <button
                type="button"
                onClick={() => setSidebarOpen(false)}
                aria-label="Close sidebar"
                className="rounded-lg p-1.5 text-slate-300 hover:bg-white/10 cursor-pointer"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            {renderNav()}
            <div className="border-t border-white/10 p-4">
              <Button
                variant="outline"
                fullWidth
                size="sm"
                leftIcon={<LogOut className="h-4 w-4" />}
                onClick={handleLogout}
                className="border-white/20 bg-transparent text-white hover:bg-white/10"
              >
                Sign Out
              </Button>
            </div>
          </aside>
        </div>
      ) : null}

      {/* Main Content */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 flex h-16 items-center justify-between border-b border-[#EAE6DF] bg-white/95 px-4 backdrop-blur-md sm:px-6 lg:px-8">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setSidebarOpen(true)}
              aria-label="Open sidebar"
              className="inline-flex h-10 w-10 items-center justify-center rounded-xl border border-[#EAE6DF] text-[#1C1E24] lg:hidden cursor-pointer"
            >
              <Menu className="h-5 w-5" />
            </button>
            <h1 className="text-base font-bold text-[#1C1E24] sm:text-lg">{portalTitle}</h1>
          </div>

          <div className="flex items-center gap-3">
            <Link to="/" className="text-xs font-semibold text-[#64748B] hover:text-[#1C1E24]">
              Storefront
            </Link>
            {user ? (
              <Link to="/profile" className="hidden items-center gap-2 sm:flex">
                <Badge tone="navy">{getRoleDisplayLabel(user.role)}</Badge>
              </Link>
            ) : null}
          </div>
        </header>

        <main className="flex-1 p-4 sm:p-6 lg:p-8">{children}</main>
      </div>
    </div>
  );
}
