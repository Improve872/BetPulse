"use client";
import Link from "next/link";
import { usePathname } from "next/navigation";
import type { ReactNode } from "react";
import { useAuth } from "@/lib/auth";
import { SiteHeader } from "@/components/site-header";
import { SiteFooter } from "@/components/site-footer";
import { cn } from "@/lib/format";
const links=[["/admin","Resumen","01"],["/admin/bets","Apuestas","02"],["/admin/markets","Mercados","03"],["/admin/users","Usuarios","04"],["/admin/incidents","Incidencias","05"],["/admin/audit","Auditoría","06"],["/admin/streams","Transmisiones","07"]];
export function AdminShell({children}:{children:ReactNode}) {
 const {user,loading}=useAuth();const path=usePathname();
 return <div className="min-h-screen bg-paper text-ink"><SiteHeader game="dota2" activeView="all" onGameChange={()=>undefined} onNavigate={()=>undefined} onLogin={()=>window.location.assign("/")} onRegister={()=>window.location.assign("/")} />
 <div className="mx-auto max-w-[1440px] px-4 py-6 sm:px-7"><div className="mb-5 flex flex-wrap items-center justify-between gap-3 border-b border-line pb-5"><div><p className="text-[10px] font-bold uppercase tracking-[.2em] text-accent-strong">Centro de operaciones</p><p className="mt-1 text-xl font-bold">Administración</p></div><Link className="rounded-lg border border-line bg-white px-4 py-2 text-xs font-semibold hover:border-accent" href="/">Volver a BetPulse ↗</Link></div>
 {loading?<p role="status" className="p-8 text-muted">Verificando acceso…</p>:!user?.roles.includes("ADMIN")?<div className="rounded-xl border border-line bg-white p-8"><h1 className="font-bold">Acceso restringido</h1><p className="mt-2 text-sm text-muted">Inicia sesión con una cuenta administradora para continuar.</p><Link href="/" className="mt-4 inline-block text-accent-strong">Volver al inicio</Link></div>:<div className="grid min-w-0 gap-6 lg:grid-cols-[190px_minmax(0,1fr)]"><aside className="min-w-0"><nav aria-label="Administración" className="flex gap-1 overflow-x-auto rounded-xl border border-line bg-white p-2 lg:sticky lg:top-5 lg:flex-col">{links.map(([href,label,index])=><Link key={href} href={href} aria-current={(href==="/admin"?path===href:path.startsWith(href))?"page":undefined} className={cn("flex min-h-11 shrink-0 items-center gap-3 rounded-lg px-3 py-2 text-sm transition",(href==="/admin"?path===href:path.startsWith(href))?"bg-navy font-semibold text-white":"text-muted hover:bg-paper hover:text-ink")}><span className="text-[10px] opacity-50">{index}</span>{label}</Link>)}</nav><p className="mt-3 hidden px-3 text-[11px] text-muted lg:block">Las acciones sensibles requieren un motivo y quedan auditadas.</p></aside><div className="min-w-0">{children}</div></div>}</div><SiteFooter/></div>;
}
