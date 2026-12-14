"use client";

import React, { useState } from "react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import {
  BookOpen, LayoutDashboard, BookCopy, Clock, Bookmark, FileText, CreditCard,
  ListChecks, Bell, User, QrCode, Settings, ShieldCheck, Users, Building2,
  Sliders, ClipboardList, BarChart3, ScanBarcode, Sun, Moon, LogOut, Menu, X, Bot
} from "lucide-react";
import { useAuth, useTheme } from "@/components/providers/AppProviders";
import { apiFetch } from "@/lib/api-client";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/primitives";

interface NavItem {
  href: string;
  label: string;
  icon: React.ComponentType<{ className?: string }>;
}

const MEMBER_NAV: NavItem[] = [
  { href: "/member", label: "Dashboard", icon: LayoutDashboard },
  { href: "/catalog", label: "Book Catalog", icon: BookOpen },
  { href: "/member/loans", label: "Current Loans & History", icon: Clock },
  { href: "/member/reservations", label: "Reservations", icon: Bookmark },
  { href: "/member/digital", label: "Digital Library", icon: FileText },
  { href: "/member/fines", label: "Fines & Payments", icon: CreditCard },
  { href: "/member/seating", label: "Study Seat & Pass", icon: Building2 },
  { href: "/member/reading-lists", label: "Reading Lists", icon: ListChecks },
  { href: "/member/notifications", label: "Notifications", icon: Bell },
  { href: "/member/card", label: "Digital ID Card", icon: QrCode },
  { href: "/member/assistant", label: "Catalog Assistant", icon: Bot },
  { href: "/member/profile", label: "Profile & Security", icon: User },
];

const LIBRARIAN_NAV: NavItem[] = [
  { href: "/librarian", label: "Circulation Desk", icon: ScanBarcode },
  { href: "/librarian/seating", label: "Live Floor Plan", icon: Building2 },
  { href: "/librarian/seating/designer", label: "Floor Plan Designer", icon: Sliders },
  { href: "/librarian/attendance", label: "Seat Attendance", icon: QrCode },
  { href: "/librarian/books", label: "Catalog & Books", icon: BookOpen },
  { href: "/librarian/inventory", label: "Inventory & Audits", icon: BookCopy },
  { href: "/librarian/members", label: "Members", icon: Users },
  { href: "/librarian/reservations", label: "Reservations", icon: Bookmark },
  { href: "/librarian/loans", label: "Loans & Overdue", icon: Clock },
  { href: "/librarian/fines", label: "Fine Collection", icon: CreditCard },
];

const ADMIN_NAV: NavItem[] = [
  { href: "/admin", label: "Analytics Dashboard", icon: BarChart3 },
  { href: "/admin/seating-analytics", label: "Seating & Revenue BI", icon: Building2 },
  { href: "/admin/seating-plans", label: "Shifts & Study Plans", icon: Clock },
  { href: "/admin/users", label: "Users & Roles", icon: Users },
  { href: "/admin/branches", label: "Branches & Policies", icon: Settings },
  { href: "/admin/acquisitions", label: "Acquisitions & POs", icon: ClipboardList },
  { href: "/admin/audit-logs", label: "Audit Logs", icon: ShieldCheck },
  { href: "/admin/settings", label: "System & Backups", icon: Sliders },
];

export function PublicNavbar() {
  const { user, logout } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const [mobileOpen, setMobileOpen] = useState(false);

  const portalHref = user?.roles.some((r) => ["SUPER_ADMIN", "LIBRARY_ADMIN"].includes(r))
    ? "/admin"
    : user?.roles.includes("LIBRARIAN")
    ? "/librarian"
    : "/member";

  return (
    <header className="sticky top-0 z-40 border-b border-border bg-surface/95 backdrop-blur">
      <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-4 sm:px-6">
        <Link href="/" className="flex items-center gap-2.5 font-semibold text-foreground">
          <span className="flex h-9 w-9 items-center justify-center rounded-lg bg-primary text-white font-bold">
            L
          </span>
          <span className="text-lg tracking-tight">LibraryOS</span>
        </Link>

        <nav className="hidden items-center gap-6 md:flex" aria-label="Primary Navigation">
          <Link href="/catalog" className="text-sm font-medium text-secondaryText hover:text-foreground">
            Public Catalog
          </Link>
          <Link href="/info" className="text-sm font-medium text-secondaryText hover:text-foreground">
            Branches & Hours
          </Link>
          <Link href="/help" className="text-sm font-medium text-secondaryText hover:text-foreground">
            Help & FAQ
          </Link>
        </nav>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={toggleTheme}
            aria-label="Toggle color theme"
            className="inline-flex h-10 w-10 items-center justify-center rounded-md border border-border bg-surface text-foreground hover:bg-muted"
          >
            {theme === "dark" ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
          </button>

          {user ? (
            <>
              <Link
                href={portalHref}
                className="inline-flex h-9 items-center justify-center rounded-md bg-primary px-3 text-xs font-medium text-white shadow-sm hover:bg-primary-hover"
              >
                Open Portal
              </Link>
              <Button size="sm" variant="outline" onClick={logout} className="hidden sm:inline-flex">
                Sign Out
              </Button>
            </>
          ) : (
            <div className="hidden items-center gap-2 sm:flex">
              <Link
                href="/login"
                className="inline-flex h-9 items-center justify-center rounded-md border border-border bg-surface px-3 text-xs font-medium text-foreground hover:bg-muted"
              >
                Sign In
              </Link>
              <Link
                href="/register"
                className="inline-flex h-9 items-center justify-center rounded-md bg-primary px-3 text-xs font-medium text-white shadow-sm hover:bg-primary-hover"
              >
                Register
              </Link>
            </div>
          )}

          <button
            type="button"
            onClick={() => setMobileOpen(!mobileOpen)}
            aria-label="Toggle navigation menu"
            className="inline-flex h-10 w-10 items-center justify-center rounded-md border border-border md:hidden"
          >
            {mobileOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
          </button>
        </div>
      </div>

      {mobileOpen && (
        <div className="border-t border-border bg-surface px-4 py-3 md:hidden space-y-2">
          <Link href="/catalog" className="block py-2 text-sm font-medium">Public Catalog</Link>
          <Link href="/info" className="block py-2 text-sm font-medium">Branches & Hours</Link>
          <Link href="/help" className="block py-2 text-sm font-medium">Help & FAQ</Link>
          {!user && (
            <div className="flex gap-2 pt-2">
              <Link href="/login" className="flex-1"><Button variant="outline" className="w-full">Sign In</Button></Link>
              <Link href="/register" className="flex-1"><Button className="w-full">Register</Button></Link>
            </div>
          )}
        </div>
      )}
    </header>
  );
}

export function PortalShell({
  title,
  section,
  children,
}: {
  title: string;
  section: "member" | "librarian" | "admin";
  children: React.ReactNode;
}) {
  const pathname = usePathname();
  const { user, isLoading, logout } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const [sidebarOpen, setSidebarOpen] = useState(false);

  const { data: unread } = useQuery<{ unreadCount: number }>({
    queryKey: ["notifications", "unread-count"],
    queryFn: () => apiFetch("/api/v1/notifications/unread-count"),
    enabled: !!user,
  });

  if (isLoading) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-canvas">
        <p className="text-sm text-secondaryText">Loading LibraryOS workspace...</p>
      </div>
    );
  }

  if (!user) {
    return (
      <div className="flex min-h-screen flex-col items-center justify-center bg-canvas p-6 text-center">
        <h1 className="text-xl font-semibold">Authentication Required</h1>
        <p className="mt-2 text-sm text-secondaryText">Please sign in to access this LibraryOS portal.</p>
        <Link href="/login" className="mt-4">
          <Button>Go to Sign In</Button>
        </Link>
      </div>
    );
  }

  const isStaff = user.roles.some((r) => ["LIBRARIAN", "LIBRARY_ADMIN", "SUPER_ADMIN"].includes(r));
  const isAdmin = user.roles.some((r) => ["LIBRARY_ADMIN", "SUPER_ADMIN"].includes(r));

  const navItems =
    section === "admin" ? ADMIN_NAV : section === "librarian" ? LIBRARIAN_NAV : MEMBER_NAV;

  return (
    <div className="flex min-h-screen bg-canvas">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-50 focus:rounded-md focus:bg-primary focus:px-4 focus:py-2 focus:text-white"
      >
        Skip to main content
      </a>

      {/* Sidebar */}
      <aside
        className={cn(
          "fixed inset-y-0 left-0 z-40 w-64 border-r border-border bg-surface transition-transform lg:static lg:translate-x-0",
          sidebarOpen ? "translate-x-0" : "-translate-x-full"
        )}
        aria-label="Portal Navigation"
      >
        <div className="flex h-16 items-center justify-between border-b border-border px-4">
          <Link href="/" className="flex items-center gap-2 font-semibold">
            <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-primary text-white font-bold">L</span>
            <span>LibraryOS</span>
          </Link>
          <button
            type="button"
            onClick={() => setSidebarOpen(false)}
            aria-label="Close sidebar"
            className="lg:hidden p-1.5 rounded-md hover:bg-muted"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Portal Switcher */}
        <div className="border-b border-border p-3 flex flex-wrap gap-1">
          <Link href="/member" className={cn("rounded px-2 py-1 text-xs font-medium", section === "member" ? "bg-primary text-white" : "bg-muted text-secondaryText hover:text-foreground")}>
            Member
          </Link>
          {isStaff && (
            <Link href="/librarian" className={cn("rounded px-2 py-1 text-xs font-medium", section === "librarian" ? "bg-primary text-white" : "bg-muted text-secondaryText hover:text-foreground")}>
              Librarian
            </Link>
          )}
          {isAdmin && (
            <Link href="/admin" className={cn("rounded px-2 py-1 text-xs font-medium", section === "admin" ? "bg-primary text-white" : "bg-muted text-secondaryText hover:text-foreground")}>
              Admin
            </Link>
          )}
        </div>

        <nav className="space-y-1 p-3 overflow-y-auto max-h-[calc(100vh-10rem)]">
          {navItems.map((item) => {
            const Icon = item.icon;
            const active = pathname === item.href;
            return (
              <Link
                key={item.href}
                href={item.href}
                onClick={() => setSidebarOpen(false)}
                className={cn(
                  "flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition-colors",
                  active
                    ? "bg-primary text-white"
                    : "text-secondaryText hover:bg-muted hover:text-foreground"
                )}
              >
                <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                <span>{item.label}</span>
              </Link>
            );
          })}
        </nav>

        <div className="border-t border-border p-3">
          <div className="mb-2 px-2">
            <p className="truncate text-sm font-medium text-foreground">{user.fullName}</p>
            <p className="truncate text-xs text-secondaryText">{user.roles.join(", ")}</p>
          </div>
          <Button variant="outline" size="sm" className="w-full justify-start" onClick={logout}>
            <LogOut className="h-4 w-4" />
            Sign Out
          </Button>
        </div>
      </aside>

      {/* Main Content */}
      <div className="flex flex-1 flex-col min-w-0">
        <header className="sticky top-0 z-30 flex h-16 items-center justify-between border-b border-border bg-surface/95 px-4 sm:px-6 backdrop-blur">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setSidebarOpen(true)}
              aria-label="Open navigation menu"
              className="inline-flex h-10 w-10 items-center justify-center rounded-md border border-border lg:hidden"
            >
              <Menu className="h-5 w-5" />
            </button>
            <h1 className="text-lg font-semibold text-foreground truncate">{title}</h1>
          </div>

          <div className="flex items-center gap-2">
            <Link
              href="/member/notifications"
              className="relative inline-flex h-10 w-10 items-center justify-center rounded-md border border-border bg-surface hover:bg-muted"
              aria-label="Notifications"
            >
              <Bell className="h-4 w-4" />
              {unread && unread.unreadCount > 0 && (
                <span className="absolute -right-1 -top-1 flex h-5 min-w-5 items-center justify-center rounded-full bg-danger px-1 text-[10px] font-bold text-white">
                  {unread.unreadCount}
                </span>
              )}
            </Link>
            <button
              type="button"
              onClick={toggleTheme}
              aria-label="Toggle theme"
              className="inline-flex h-10 w-10 items-center justify-center rounded-md border border-border bg-surface hover:bg-muted"
            >
              {theme === "dark" ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
            </button>
            <Link
              href="/member/profile"
              aria-label="Account settings"
              className="inline-flex h-10 w-10 items-center justify-center rounded-md border border-border bg-surface hover:bg-muted"
            >
              <Settings className="h-4 w-4" />
            </Link>
          </div>
        </header>

        <main id="main-content" className="flex-1 p-4 sm:p-6">
          <div className="mx-auto max-w-7xl">{children}</div>
        </main>
      </div>
    </div>
  );
}
