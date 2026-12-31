package com.beicheng.mononetwork;
import android.app.Activity;
import android.widget.*;
import android.view.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.content.res.*;

final class Style {
 final Activity a;
 final LinearLayout page;
 final boolean dark;
 final int ink,muted,accent,soft,edge,card,base,solid;
 int c(String s){return Color.parseColor(s);}
 int dp(int n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
 GradientDrawable box(int color,int radius){
  GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
 }
 LinearLayout.LayoutParams lp(int gap){
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(gap);return p;
 }
 Style(Activity a,String title,String version){
  this.a=a;dark=(a.getResources().getConfiguration().uiMode&48)==32;
  ink=c(dark?"#EFF3FC":"#172139");muted=c(dark?"#B3BDD1":"#55627B");
  solid=c("#00695E");accent=dark?c("#62DFC4"):solid;soft=c(dark?"#273342":"#D8F6ED");
  edge=c(dark?"#424E61":"#D8DEEA");card=c(dark?"#1A222F":"#FFFFFF");base=c(dark?"#10151E":"#F3F5FA");
  ScrollView scroll=new ScrollView(a);scroll.setBackgroundColor(base);
  page=new LinearLayout(a);page.setOrientation(1);page.setPadding(dp(16),dp(20),dp(16),dp(34));scroll.addView(page);
  if(android.os.Build.VERSION.SDK_INT>=35)scroll.setOnApplyWindowInsetsListener((v,i)->{
   Insets b=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
   v.setPadding(b.left,b.top,b.right,b.bottom);return i;});
  a.setContentView(scroll);page.setFocusableInTouchMode(true);page.requestFocus();
  LinearLayout row=row(page);row.setGravity(Gravity.CENTER_VERTICAL);
  ImageView logo=new ImageView(a);logo.setImageResource(R.mipmap.launcher);row.addView(logo,dp(50),dp(50));
  LinearLayout col=new LinearLayout(a);col.setOrientation(1);col.setPadding(dp(12),0,0,0);
  row.addView(col,new LinearLayout.LayoutParams(0,-2,1));
  label(col,"MONO BOX   /   "+version,12,accent,true,0).setLetterSpacing(.09f);
  label(col,title,24,ink,true,1);
 }
 LinearLayout row(LinearLayout parent){LinearLayout r=new LinearLayout(a);parent.addView(r,lp(0));return r;}
 LinearLayout section(String title){
  LinearLayout b=new LinearLayout(a);b.setOrientation(1);b.setPadding(dp(16),dp(15),dp(16),dp(16));
  b.setBackground(box(card,20));page.addView(b,lp(14));label(b,title,18,ink,true,0);return b;
 }
 TextView label(LinearLayout b,String value,int size,int color,boolean bold,int gap){
  TextView t=new TextView(a);t.setText(value);t.setTextSize(size);t.setTextColor(color);
  if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);t.setLineSpacing(dp(2),1);b.addView(t,lp(gap));return t;
 }
 void hint(LinearLayout b,String s){label(b,s,13,muted,false,7);}
 void input(LinearLayout b,EditText e){
  GradientDrawable bg=box(base,12);bg.setStroke(dp(1),edge);
  GradientDrawable focus=box(card,12);focus.setStroke(dp(2),accent);
  StateListDrawable states=new StateListDrawable();states.addState(new int[]{android.R.attr.state_focused},focus);states.addState(new int[0],bg);
  e.setBackground(states);e.setPadding(dp(12),dp(12),dp(12),dp(12));e.setMinHeight(dp(50));e.setTextColor(ink);e.setHintTextColor(muted);
  e.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);b.addView(e,lp(5));
 }
 Button action(LinearLayout b,String name,boolean main,View.OnClickListener listener){
  Button v=new Button(a);v.setText(name);v.setAllCaps(false);v.setTextSize(15);v.setTypeface(Typeface.DEFAULT_BOLD);
  v.setTextColor(main?Color.WHITE:accent);v.setStateListAnimator(null);v.setElevation(0);
  v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30808080),box(main?solid:soft,14),null));
  v.setPadding(dp(8),dp(10),dp(8),dp(10));v.setMinHeight(dp(50));v.setOnClickListener(listener);
  LinearLayout.LayoutParams p=lp(10);if(b.getOrientation()==0){p.width=0;p.weight=1;if(b.getChildCount()>0)p.setMarginStart(dp(8));}
  b.addView(v,p);return v;
 }
}