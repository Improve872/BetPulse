import {test,expect} from "@playwright/test";
async function login(api:import("@playwright/test").APIRequestContext) {
 const csrf=await (await api.get("/api/auth/csrf")).json();
 const r=await api.post("/api/auth/login",{headers:{[csrf.headerName]:csrf.token},data:{email:process.env.E2E_ADMIN_EMAIL??"admin@betpulse.local",password:process.env.E2E_ADMIN_PASSWORD??"Admin123!"}});expect(r.ok(),await r.text()).toBeTruthy();
}
test("admin: navegación, filtros, ficha y auditoría responsive",async({page,context})=>{
 await login(context.request);const errors:string[]=[];page.on("pageerror",e=>errors.push(e.message));
 await page.goto("/admin");await expect(page.getByRole("heading",{name:"Resumen operativo"})).toBeVisible();await expect(page.getByRole("heading",{name:"Fuentes de datos"})).toBeVisible();
 await page.screenshot({path:test.info().outputPath("admin-dashboard.png"),fullPage:true});
 for(const [label,title] of [["Mercados","Mercados"],["Apuestas","Apuestas"],["Incidencias","Incidencias"],["Auditoría","Auditoría"],["Usuarios","Usuarios"],["Transmisiones","Transmisiones"]]) {
  await page.getByRole("navigation",{name:"Administración"}).getByRole("link",{name:label}).click();
  if(label!=="Transmisiones")await expect(page.getByRole("heading",{name:title,exact:true})).toBeVisible();
  await expect(page.locator("section[aria-labelledby=console-title]").getByRole("alert")).toHaveCount(0);
 }
 await page.goto("/admin/users");await page.getByRole("textbox",{name:"Buscar en la lista"}).fill("admin@betpulse.local");await page.getByRole("button",{name:"Buscar",exact:true}).click();
 await page.getByRole("link",{name:"Ver ficha"}).first().click();await expect(page.getByRole("heading",{name:"Ficha de usuario"})).toBeVisible();
 await page.getByRole("button",{name:"Movimientos",exact:true}).click();await expect(page.locator("section[aria-labelledby=console-title]").getByRole("alert")).toHaveCount(0);
 await page.goto("/admin/markets");await page.getByRole("combobox",{name:"Deporte"}).selectOption("DOTA_SERIES");
 await page.screenshot({path:test.info().outputPath("admin-markets.png"),fullPage:true});
 await page.setViewportSize({width:390,height:844});await expect(page.getByRole("heading",{name:"Mercados",exact:true})).toBeVisible();expect(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth)).toBeTruthy();
 await page.screenshot({path:test.info().outputPath("admin-mobile.png"),fullPage:true});expect(errors).toEqual([]);
});
test("admin: suspensión y reanudación de serie requieren motivo y confirmación",async({page,context})=>{
 await login(context.request);
 // Recover only administrative locks created by an interrupted QA run.
 const pending=await (await context.request.get("/api/admin/console/markets?sport=DOTA_SERIES&status=SUSPENDED")).json();
 for(const item of pending.items) if(item.admin_suspended&&String(item.suspension_reason).startsWith("Verificación E2E")) {
  const csrf=await (await context.request.get("/api/auth/csrf")).json();
  const restored=await context.request.post(`/api/admin/markets/${item.id}/resume`,{headers:{[csrf.headerName]:csrf.token},data:{reason:"Limpiar bloqueo de una prueba E2E interrumpida"}});expect(restored.ok()).toBeTruthy();
 }
 const r=await context.request.get("/api/admin/console/markets?sport=DOTA_SERIES&status=OPEN");expect(r.ok()).toBeTruthy();const data=await r.json();
 test.skip(!data.items.length,"No hay series reales abiertas en este entorno.");const market=data.items[0];
 await page.goto(`/admin/markets?q=${encodeURIComponent(market.match_id)}`);
 const row=page.getByRole("row").filter({hasText:market.match_id}).first();await row.getByRole("button",{name:"Suspender",exact:true}).click();
 let dialog=page.getByRole("dialog");await expect(dialog.getByRole("heading",{name:"Suspender mercado"})).toBeVisible();
 await dialog.getByLabel("Motivo",{exact:true}).fill("Verificación E2E de bloqueo administrativo");await dialog.getByRole("checkbox").check();await dialog.getByRole("button",{name:"Confirmar",exact:true}).click();await expect(dialog).toHaveCount(0);
 await expect(row.getByText("Bloqueo administrativo",{exact:true})).toBeVisible();await row.getByRole("button",{name:"Reanudar",exact:true}).click();
 dialog=page.getByRole("dialog");await dialog.getByLabel("Motivo",{exact:true}).fill("Verificación finalizada; levantar bloqueo de prueba");await dialog.getByRole("checkbox").check();await dialog.getByRole("button",{name:"Confirmar",exact:true}).click();await expect(dialog).toHaveCount(0);
 await expect(row.getByText("Bloqueo administrativo",{exact:true})).toHaveCount(0);await expect(row.getByRole("button",{name:"Suspender",exact:true})).toBeVisible();
});
test("admin: una sesión anónima no ve la consola",async({page})=>{await page.goto("/admin");await expect(page.getByRole("heading",{name:"Acceso restringido"})).toBeVisible();await expect(page.getByRole("navigation",{name:"Administración"})).toHaveCount(0);});

test("admin: reintentar ajuste tras perder la respuesta no duplica saldo",async({page,context})=>{
 await login(context.request);
 const users=await (await context.request.get("/api/admin/console/users?q=admin%40betpulse.local")).json();const admin=users.items.find((u:{email:string})=>u.email==="admin@betpulse.local");expect(admin).toBeTruthy();
 const before=Number(admin.available_cents);let dropped=false;
 await page.route(`**/api/admin/users/${admin.id}/wallet-adjustments`,async route=>{const response=await route.fetch();if(!dropped){dropped=true;await route.abort("failed");}else await route.fulfill({response});});
 await page.goto(`/admin/users/${admin.id}`);await page.getByRole("button",{name:/Acreditar saldo/}).click();
 const dialog=page.getByRole("dialog");await dialog.getByLabel("Importe en soles").fill("1.00");await dialog.getByLabel("Motivo",{exact:true}).fill("QA de reintento idempotente; se revierte al terminar");await dialog.getByRole("checkbox").check();
 try {
  await dialog.getByRole("button",{name:"Confirmar",exact:true}).click();await expect(dialog.getByRole("alert")).toBeVisible();
  await dialog.getByRole("button",{name:"Confirmar",exact:true}).click();await expect(dialog).toHaveCount(0);
  const after=await (await context.request.get(`/api/admin/console/users/${admin.id}`)).json();expect(Number(after.available_cents)).toBe(before+100);
 } finally {
  const after=await (await context.request.get(`/api/admin/console/users/${admin.id}`)).json();
  if(Number(after.available_cents)>before){const csrf=await (await context.request.get("/api/auth/csrf")).json();const reverted=await context.request.post(`/api/admin/users/${admin.id}/wallet-adjustments`,{headers:{[csrf.headerName]:csrf.token,"Idempotency-Key":`cleanup-${Date.now()}`},data:{amountCents:before-Number(after.available_cents),reason:"Revertir el ajuste temporal de la prueba E2E"}});expect(reverted.ok()).toBeTruthy();}
 }
});
