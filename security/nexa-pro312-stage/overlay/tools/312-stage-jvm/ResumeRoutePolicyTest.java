package com.example.silenttimer;
final class ResumeRoutePolicyTest {
 static int count;static void yes(boolean value,String what){if(!value)throw new AssertionError(what);count++;}
 static void fail(Runnable r){try{r.run();}catch(IllegalArgumentException ex){count++;return;}throw new AssertionError("invalid route accepted");}
 public static void main(String[] args) {
  ResumeRoutePolicy p=new ResumeRoutePolicy();
  ResumeRoutePolicy.Route asset=ResumeRoutePolicy.Route.assets(ResumeRoutePolicy.AssetTab.HISTORY,421);
  ResumeRoutePolicy.Route homeChild=ResumeRoutePolicy.Route.page(ResumeRoutePolicy.Page.FINANCE,12);
  yes(!p.start(1),"no phantom launch");
  yes(p.capture(asset,11,101),"top capture");
  yes(!p.capture(homeChild,12,101),"cascade first wins");
  yes(p.start(20),"begin auth");
  yes(!p.start(21),"one pending");
  yes(p.consume(19,true,102)==null&&p.pending(),"stale result cannot release");
  yes(p.consume(20,true,0)==null&&p.hasRoute()&&!p.pending(),"expired result retains hidden route");
  yes(p.start(22),"fresh auth");
  yes(p.consume(22,true,101)==null&&p.hasRoute(),"old session cannot restore");
  yes(p.start(23),"fresh request");
  yes(p.consume(23,true,103)==asset,"same route exact");
  yes(!p.hasRoute()&&!p.pending(),"consumed once");
  yes(p.consume(23,true,103)==null,"duplicate no relaunch");
  yes(p.capture(homeChild,12,0)&&p.start(24),"other route");
  yes(p.consume(24,false,0)==null&&!p.hasRoute(),"cancel discard");
  yes(p.capture(asset,13,104)&&p.start(25),"relock");
  p.invalidateOwner(99);yes(p.pending(),"unrelated owner invalidation ignored");
  p.invalidateOwner(13);yes(!p.pending()&&!p.hasRoute(),"owner invalidation");
  yes(p.consume(25,true,105)==null,"late owner result");
  yes(p.capture(asset,13,104)&&p.start(26),"new");
  p.discard();yes(!p.hasRoute()&&!p.pending(),"logout discard");
  yes(p.consume(26,true,106)==null,"logout not revived");
  yes(new ResumeRoutePolicy().consume(26,true,106)==null,"process death no unsafe route");
  fail(()->ResumeRoutePolicy.Route.page(ResumeRoutePolicy.Page.ASSETS,0));
  fail(()->ResumeRoutePolicy.Route.page(ResumeRoutePolicy.Page.TODAY,-1));
  yes(asset.tab==ResumeRoutePolicy.AssetTab.HISTORY&&asset.scroll==421,"typed same tab/scroll");
  System.out.println("PASS "+count+" local policy assertions, no Activity/auth runtime");
 }
}
