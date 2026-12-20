package com.cawfee83.logistics;

public class ShiftCheck {
    public static void main(String[] args){
        var queue=new MailboxLine();
        assert queue.join(11,0)==0;
        assert queue.join(22,0)==1;
        assert queue.join(33,0)==2;
        assert queue.join(33,6)==2;
        assert queue.join(22,6)==1;
        assert queue.join(22,11)==0;
        assert queue.join(33,11)==1;
        assert queue.join(33,22)==0;
        for(int id=1;id<=4;id++){
            int snacks=0;
            for(int tick=0;tick<360;tick++)if(Shift.snack(tick,id))snacks++;
            assert snacks==80;
        }
        assert Shift.next(12200,true,false,false,true)==4;
        assert Shift.next(12200,true,false,true,false)==5;
        assert Shift.next(15000,true,false,true,false)==9;
        int[] lanes=new int[14];
        for(int i=0;i<Shift.SPOTS;i++)lanes[Shift.laneX(i)]++;
        for(int x=0;x<14;x++)assert lanes[x]==((x>=2&&x<=4||x>=9&&x<=11)?8:0);
        assert Shift.pauseTicks(0)==120&&Shift.pauseTicks(14)==400;
        for(int sign:new int[]{-1,1}){
            double mattress=9.0/16;
            assert !Shift.arrived(0,-mattress,0);
            assert Shift.onMattress(sign,mattress,0);
            assert Shift.onMattress(0,mattress,sign);
            assert Shift.onMattress(sign,mattress,sign);
            assert !Shift.onMattress(0,1,0);
            assert !Shift.onMattress(3,mattress,0);
            assert !Shift.onMattress(0,0,0);
            assert Shift.arrived(0,0,0);
            assert !Shift.arrived(1.25*sign,0,0);
            assert Shift.finalStep(1.25*sign,0,0);
            assert Shift.finalStep(0,0,1.25*sign);
            assert Shift.arrived(.4*sign,0,.4);
            assert !Shift.finalStep(.4*sign,0,.4);
            assert !Shift.finalStep(0,sign,0);
            assert !Shift.arrived(0,sign,0);
            assert !Shift.finalStep(2*sign,0,0);
        }
        for(long day:new long[]{0,24000,24000L*100000}){
            for(boolean power:new boolean[]{false,true}){
                for(boolean recall:new boolean[]{false,true}){
                    for(int t:new int[]{0,12199,12200,14999,15000,23999}){
                        long now=day+t;
                        boolean work=t<12200&&power&&!recall;
                        assert Shift.next(now,power,recall,false,false)==0;
                        assert Shift.next(now,power,recall,false,true)==(work?3:4);
                        int action=Shift.next(now,power,recall,true,false);
                        assert action==(work?2:t>=15000?9:recall?7:t>=12200?5:1);
                    }
                }
            }
        }
        for(int mask=0;mask<16;mask++)for(int i=0;i<4;i++){
            int bit=Shift.bit(i);
            assert Integer.bitCount(bit)==1;
            assert ((mask|bit)&~bit)==(mask&~bit);
            assert bit<=8;
        }
        System.out.println("Courier schedule, equipment, recall and station masks passed");
    }
}
