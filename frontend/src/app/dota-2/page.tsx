import { SportsBoard } from "@/components/sports-board";
import { getDotaFixtures } from "@/lib/sports";
export const dynamic = "force-dynamic";
export default async function DotaPage() {
  return <SportsBoard data={await getDotaFixtures()} sport="dota" />;
}
