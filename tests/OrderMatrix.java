package com.cawfee83.logistics;

import java.util.List;
import net.minecraft.world.item.*;

// Enumerate decisions around both the reorder point and the repeat batch.
// The independent oracle uses only counts. No production demand helpers.
final class OrderMatrix {
    static void check(){
        int cases=0;
        var options=List.of(new ItemStack(Items.BEEF),new ItemStack(Items.CHICKEN));
        var player=OrderNote.plain(options.getFirst());
        var draft=new OrderNote("guardian_food",64,options,new int[]{1,1},new int[2]);
        int[] edges={0,1,15,16,31,32,33,63,64};
        for(String key:List.of("guardian_food","cow_feed","pig_feed","chicken_feed","sheep_feed","farmer","forestry_supplies","mine_supplies","compost"))
        for(int shortage=1;shortage<=64;shortage++)
        for(int stock:edges)for(int pending:edges){
            int a=pending/2,b=pending-a;
            var one=a==0?null:new OrderNote(key,a,options,new int[]{1,1},new int[2]);
            var two=b==0?null:new OrderNote(key,b,options,new int[]{1,1},new int[2]);
            var slots=new OrderNote[]{one,two,player,draft};
            var papers=new WorkerMail.Papers(null,key,slots,new boolean[]{false,false,false,true});
            var inbox=new OrderReview(List.of(options.get(1).copyWithCount(stock)));
            var demand=new OrderNote(key,shortage,options,new int[]{1,1},new int[2]);
            papers.allocate(demand,inbox,true,true);
            int live=Math.max(0,shortage-stock);
            int uncovered=Math.max(0,live-pending);
            int fresh=papers.fresh==null?0:papers.fresh.remaining;
            int kept=0;
            for(int i=0;i<2;i++)if(papers.retained[i]!=null)kept+=papers.retained[i].remaining;
            String context=key+" deficit="+shortage+" inbox="+stock+" outstanding="+pending;
            assert kept==Math.min(live,pending):context;
            assert fresh==(pending==0||uncovered>=32?uncovered:0):context;
            assert papers.retained[2]==null&&papers.retained[3]==null:context;
            assert player.remaining==1&&draft.remaining==64:context;
            assert (one==null||one.remaining==a)&&(two==null||two.remaining==b):context;
            cases++;
        }
        System.out.println("MAD worker order matrix passed "+cases+" cases");
    }
}
