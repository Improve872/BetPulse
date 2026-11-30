import { AdminConsole } from "@/components/admin-console";
export default async function Page({params}:{params:Promise<{id:string}>}) {return <AdminConsole mode="user" userId={(await params).id}/>;}
