package com.beicheng.mononetwork;
public class NetworkPolicyTest {
    public static void main(String[] args) {
        assert NetworkPolicy.seconds(true,3,2)==3;
        assert NetworkPolicy.seconds(false,3,2)==2;
        assert NetworkPolicy.seconds(true,0,60)==0;
        assert NetworkPolicy.seconds(false,0,60)==60;
        assert NetworkPolicy.seconds(false,35,1)==1;
        assert NetworkPolicy.seconds(true,35,1)==35;
        assert NetworkPolicy.seconds(true,-1,25)==NetworkPolicy.CELL_DEFAULT;
        assert NetworkPolicy.seconds(false,25,61)==NetworkPolicy.WIFI_DEFAULT;
        assert NetworkPolicy.parseDelay(" 0 ")==0;
        assert NetworkPolicy.parseDelay("60")==60;
        for(String s:new String[]{"","-1","61","1.5","abcd","2147483648"}){
            try{NetworkPolicy.parseDelay(s);throw new AssertionError(s);}catch(IllegalArgumentException ok){}
        }
        NetworkPolicy p=new NetworkPolicy();
        p.reset(false);
        assert !p.shouldSync("WIFI","A");
        assert !p.shouldSync("WIFI","A");
        assert p.shouldSync("WIFI","B");
        assert p.shouldSync("CELLULAR",null);
        p.reset(false);
        assert !p.shouldSync("CELLULAR",null);
        p.reset(true);
        assert p.shouldSync("WIFI","A");
        assert !p.shouldSync("WIFI","A");
    }
}
