import { expect, test } from "@playwright/test";
import { randomUUID } from "node:crypto";
import type { FixturesResponse } from "../src/lib/sports";

test("Dota prepartida: navegación y diseño móvil", async ({ page }) => {
  const errors: string[] = [];
  page.on("pageerror", e => errors.push(e.message));
  await page.goto("/dota-2");
  await expect(page.getByRole("heading", {name:"Dota 2",exact:true})).toBeVisible();
  await expect(page.getByRole("link", {name:"Data: SportStatsAPI"})).toBeVisible();
  await page.screenshot({path:test.info().outputPath("dota-desktop.png"),fullPage:true});
  await page.setViewportSize({width:390,height:844});
  await expect(page.getByRole("heading", {name:"Dota 2",exact:true})).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBeTruthy();
  await page.screenshot({path:test.info().outputPath("dota-mobile.png"),fullPage:true});
  expect(errors).toEqual([]);
});

test("Dota prepartida: apuesta sobre serie real disponible", async ({page,context}) => {
  const api=context.request;
  const response=await api.get("/api/sports/dota/fixtures");expect(response.ok()).toBeTruthy();
  const data=await response.json() as FixturesResponse;
  const fixture=data.leagues.flatMap(l=>l.fixtures).find(f=>f.markets.some(m=>m.status==="OPEN"));
  test.skip(!fixture,"Sin calendario apostable en este entorno; no se inventan series.");
  if(!fixture)return;
  let csrf=await (await api.get("/api/auth/csrf")).json();
  const registration=await api.post("/api/auth/register",{headers:{[csrf.headerName]:csrf.token},data:{displayName:"M3c QA",email:`m3c-${randomUUID()}@betpulse.test`,password:"Secret123",acceptsTerms:true,isAdult:true}});
  expect(registration.status()).toBe(201);
  csrf=await (await api.get("/api/auth/csrf")).json();
  const deposited=await api.post("/api/wallet/deposits",{headers:{[csrf.headerName]:csrf.token,"Idempotency-Key":randomUUID()},data:{amountCents:10000}});expect(deposited.ok()).toBeTruthy();
  await page.goto("/dota-2");
  await page.getByRole("searchbox").fill(fixture.home.name);
  await page.getByRole("button",{name: new RegExp(`${fixture.home.name} vs`, "i")}).first().click();
  const modal=page.getByRole("dialog");await expect(modal).toBeVisible();
  await modal.getByRole("button",{name:new RegExp(fixture.home.name+" ")}).first().click();
  await modal.getByRole("button",{name:/Cerrar|Close/i}).click();
  const slip=page.locator("#bet-slip");await expect(slip).toContainText(fixture.home.name);
  await slip.locator('input[inputmode="decimal"]').fill("10");
  await slip.getByRole("button",{name:/Apostar|Place bet/i}).click();
  await expect(slip.getByText(/Apuesta registrada|Bet placed/i)).toBeVisible();
  const bets=await (await api.get("/api/bets")).json();expect(bets.some((b:{matchId:string;status:string})=>b.matchId===`DS:${fixture.id}`&&b.status==="PLACED")).toBeTruthy();
  const balance=await (await api.get("/api/wallet")).json();expect(balance.availableCents).toBe(9000);expect(balance.heldCents).toBe(1000);
});
