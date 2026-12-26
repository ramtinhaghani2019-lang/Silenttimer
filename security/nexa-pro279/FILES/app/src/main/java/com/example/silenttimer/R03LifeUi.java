package com.example.silenttimer;
import android.content.Context;
import android.widget.ArrayAdapter;
import android.widget.Button;
import java.util.Arrays;
import java.util.List;
/** Explicit visual-only scope for everyday life modules. */
final class R03LifeUi {
    private R03LifeUi(){}
    static boolean enabled(Context c){return c instanceof NexaListActivity||c instanceof HomeCareActivity||c instanceof VehicleActivity||c instanceof GarageActivity||c instanceof AnnualOccasionsActivity||c instanceof OccasionEditActivity||R03DocumentUi.enabled(c);}
    static ArrayAdapter<String> adapter(Context c,int layout,String[] values){return adapter(c,layout,Arrays.asList(values));}
    static ArrayAdapter<String> adapter(Context c,int layout,List<String> values){
        ArrayAdapter<String> a=R03PlannerUi.plannerAdapter(c,layout,values);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return a;
    }
    static void tab(Context c,Button b,boolean selected){
        R03HomeUi.preset(c,b,selected);b.setSelected(selected);b.setMinimumHeight(UiKit.dp(c,48));
    }
}
