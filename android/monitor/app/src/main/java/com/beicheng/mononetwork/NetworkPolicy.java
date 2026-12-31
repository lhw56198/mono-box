package com.beicheng.mononetwork;

// One baseline per service session. Unidentified networks never replace it.
final class NetworkPolicy {
    static final String CELL_KEY="delayToCellSeconds", WIFI_KEY="delayToWifiSeconds";
    static final int CELL_DEFAULT=3, WIFI_DEFAULT=2, MAX_SECONDS=60;
    static int parseDelay(String value){
        int seconds=Integer.parseInt(value.trim());
        if(seconds<0||seconds>MAX_SECONDS)throw new IllegalArgumentException();
        return seconds;
    }
    static int seconds(boolean cellular,int cell,int wifi){
        int s=cellular?cell:wifi;
        return s>=0&&s<=MAX_SECONDS?s:(cellular?CELL_DEFAULT:WIFI_DEFAULT);
    }
    private String baseline;
    private boolean explicit;
    void reset(boolean fromUi) { baseline=null; explicit=fromUi; }
    boolean shouldSync(String type,String ssid) {
        String current=type+"|"+("WIFI".equals(type)?ssid:"");
        if(current.equals(baseline)) return false;
        boolean apply=explicit || baseline!=null;
        baseline=current;
        explicit=false;
        return apply;
    }
}
