"use client";

import React from "react";
import { cn } from "@/lib/utils";
import { AlertTriangle, CheckCircle2, Clock, Info, XCircle } from "lucide-react";

export function Button({
  className,
  variant = "primary",
  size = "md",
  ...props
}: React.ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: "primary" | "secondary" | "outline" | "danger" | "ghost";
  size?: "sm" | "md" | "lg";
}) {
  const variants = {
    primary: "bg-primary text-white hover:bg-primary-hover shadow-sm",
    secondary: "bg-muted text-foreground hover:opacity-90",
    outline: "border border-border bg-surface text-foreground hover:bg-muted",
    danger: "bg-danger text-white hover:opacity-90",
    ghost: "text-foreground hover:bg-muted",
  };
  const sizes = {
    sm: "h-9 px-3 text-xs",
    md: "h-10 px-4 text-sm",
    lg: "h-11 px-5 text-base",
  };
  return (
    <button
      className={cn(
        "inline-flex items-center justify-center gap-2 rounded-md font-medium transition-colors disabled:opacity-50 disabled:pointer-events-none min-h-[36px]",
        variants[variant],
        sizes[size],
        className
      )}
      {...props}
    />
  );
}

export function Input({ className, ...props }: React.InputHTMLAttributes<HTMLInputElement>) {
  return (
    <input
      className={cn(
        "w-full rounded-md border border-border bg-surface px-3 py-2 text-sm text-foreground placeholder:text-secondaryText focus:border-primary focus:outline-none disabled:opacity-50 min-h-[40px]",
        className
      )}
      {...props}
    />
  );
}

export function Select({ className, children, ...props }: React.SelectHTMLAttributes<HTMLSelectElement>) {
  return (
    <select
      className={cn(
        "w-full rounded-md border border-border bg-surface px-3 py-2 text-sm text-foreground focus:border-primary focus:outline-none min-h-[40px]",
        className
      )}
      {...props}
    >
      {children}
    </select>
  );
}

export function Card({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return (
    <div
      className={cn("rounded-xl border border-border bg-surface p-5 shadow-sm", className)}
      {...props}
    />
  );
}

export function StatusBadge({ status }: { status: string }) {
  const norm = status.toUpperCase();
  if (["AVAILABLE", "ACTIVE", "PAID", "SUCCEEDED", "FULFILLED", "COMPLETED", "SENT"].includes(norm)) {
    return (
      <span className="inline-flex items-center gap-1 rounded-full bg-emerald-500/10 px-2.5 py-0.5 text-xs font-medium text-success border border-emerald-500/20">
        <CheckCircle2 className="h-3 w-3" aria-hidden="true" />
        {norm}
      </span>
    );
  }
  if (["RESERVED", "WAITING", "ALLOCATED", "PARTIALLY_PAID", "PENDING", "IN_TRANSIT", "UNDER_REPAIR"].includes(norm)) {
    return (
      <span className="inline-flex items-center gap-1 rounded-full bg-amber-500/10 px-2.5 py-0.5 text-xs font-medium text-warning border border-amber-500/20">
        <Clock className="h-3 w-3" aria-hidden="true" />
        {norm}
      </span>
    );
  }
  if (["OVERDUE", "LOST", "DAMAGED", "SUSPENDED", "UNPAID", "FAILED", "EXPIRED", "DEAD_LETTER"].includes(norm)) {
    return (
      <span className="inline-flex items-center gap-1 rounded-full bg-red-500/10 px-2.5 py-0.5 text-xs font-medium text-danger border border-red-500/20">
        <XCircle className="h-3 w-3" aria-hidden="true" />
        {norm}
      </span>
    );
  }
  return (
    <span className="inline-flex items-center gap-1 rounded-full bg-muted px-2.5 py-0.5 text-xs font-medium text-secondaryText border border-border">
      <Info className="h-3 w-3" aria-hidden="true" />
      {norm}
    </span>
  );
}

export function Skeleton({ className }: { className?: string }) {
  return <div className={cn("animate-pulse rounded-md bg-muted", className)} aria-hidden="true" />;
}

export function EmptyState({
  title,
  description,
  action,
}: {
  title: string;
  description: string;
  action?: React.ReactNode;
}) {
  return (
    <div className="flex flex-col items-center justify-center rounded-xl border border-dashed border-border bg-surface/50 px-6 py-12 text-center">
      <Info className="mb-3 h-8 w-8 text-secondaryText" aria-hidden="true" />
      <h3 className="text-base font-semibold text-foreground">{title}</h3>
      <p className="mt-1 max-w-md text-sm text-secondaryText">{description}</p>
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}

export function ConfirmDialog({
  open,
  title,
  message,
  confirmLabel = "Confirm",
  danger = true,
  onConfirm,
  onCancel,
}: {
  open: boolean;
  title: string;
  message: string;
  confirmLabel?: string;
  danger?: boolean;
  onConfirm: () => void;
  onCancel: () => void;
}) {
  if (!open) return null;
  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="confirm-dialog-title"
    >
      <Card className="w-full max-w-md space-y-4">
        <div className="flex items-start gap-3">
          <AlertTriangle className={cn("h-6 w-6 shrink-0", danger ? "text-danger" : "text-warning")} aria-hidden="true" />
          <div>
            <h2 id="confirm-dialog-title" className="text-lg font-semibold text-foreground">
              {title}
            </h2>
            <p className="mt-1 text-sm text-secondaryText">{message}</p>
          </div>
        </div>
        <div className="flex justify-end gap-2">
          <Button variant="outline" onClick={onCancel}>
            Cancel
          </Button>
          <Button variant={danger ? "danger" : "primary"} onClick={onConfirm}>
            {confirmLabel}
          </Button>
        </div>
      </Card>
    </div>
  );
}
