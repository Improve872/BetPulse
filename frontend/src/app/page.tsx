import { HomeLobby } from "@/components/home-lobby";
import { getLobbyData } from "@/lib/catalog";
import { getLiveMarkets } from "@/lib/markets";
import { getBasketballFixtures, getFixtures, getDotaFixtures } from "@/lib/sports";

export const dynamic = "force-dynamic";

export default async function Home() {
  const [data, markets, soccer, basketball, dotaSeries] = await Promise.all([
    getLobbyData(),
    getLiveMarkets(),
    getFixtures(),
    getBasketballFixtures(),
    getDotaFixtures(),
  ]);

  return (
    <HomeLobby
      data={data}
      markets={markets}
      soccer={soccer}
      basketball={basketball}
      dotaSeries={dotaSeries}
    />
  );
}
