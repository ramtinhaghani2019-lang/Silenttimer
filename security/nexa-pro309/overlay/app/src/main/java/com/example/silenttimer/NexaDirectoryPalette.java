package com.example.silenttimer;

/** Presentation-only category identity; no preference, data, or permission writes. */
final class NexaDirectoryPalette {
    private NexaDirectoryPalette(){}
    private static final int[] ORBIT_DARK={0xFF8EEFFF,0xFF81E3C0,0xFFB8AEFF,0xFFEAC07B,0xFF90CEFF,0xFFF3A6C8};
    private static final int[] ORBIT_LIGHT={0xFF00677E,0xFF006C50,0xFF5440A5,0xFF80500D,0xFF1E608E,0xFF923860};
    private static final int[] CLASSIC_DARK={0xFFF0C66F,0xFFF0C66F,0xFF92D6E8,0xFFADD4A2,0xFFD8B6E9,0xFFFFB3AA};
    private static final int[] CLASSIC_LIGHT={0xFF785019,0xFF785019,0xFF155D75,0xFF36613B,0xFF6D4369,0xFF87453E};
    static int accent(boolean orbit,boolean dark,int group){
        int[] p=orbit?(dark?ORBIT_DARK:ORBIT_LIGHT):(dark?CLASSIC_DARK:CLASSIC_LIGHT);
        if(group<0||group>=p.length)throw new IllegalArgumentException("Invalid directory group");
        return p[group];
    }
    static int mix(int base,int accent,int pct){
        if(pct<0||pct>100)throw new IllegalArgumentException("Invalid tint");
        int a=100-pct;
        return 0xFF000000|(((((base>>>16)&255)*a+((accent>>>16)&255)*pct+50)/100)<<16)
                |(((((base>>>8)&255)*a+((accent>>>8)&255)*pct+50)/100)<<8)
                |(((base&255)*a+(accent&255)*pct+50)/100);
    }
}
