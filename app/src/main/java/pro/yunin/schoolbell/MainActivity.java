package pro.yunin.schoolbell;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.Editable;
import android.util.TypedValue;
import java.util.ArrayList;
import java.util.List;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public final class MainActivity extends Activity {
    private Repository repo;
    private Updater updater;
    private TextView updateState;
    private boolean resumed, waitingInstallPermission;
    private LinearLayout root, content;
    private TextView next, source, headline, nextDetails, homeStatus, homeTimer, startTime, endTime, homeWarning;
    private LinearLayout homeDetailsPanel, nextPanel;
    private ProgressTrackView homeTrack;
    private ImageButton soundButton;
    private Switch soundSwitch;
    private boolean syncingSound;
    private String shownSound;
    private TextView pauseButton;
    private ScrollView scroll;
    private int lastBuiltPage=-1;
    private final TextView[] soundNames=new TextView[3];
    private CustomBells custom;
    private IndicatorView indicator;
    private int page, chosenDay=-1,pendingAudio=-1;
    private TextView lockState;
    private TextView durationTime;
    private static final int AUDIO_PERMISSION=6;
    private long renderedRevision=Long.MIN_VALUE, lastWidget=0;
    private Schedule.Slot renderedActiveSlot;
    private int renderedActiveDay=-1;
    private boolean light;
    private int bg, card, ink, muted, accent;
    private final Handler h=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){public void run(){update();h.postDelayed(this,1000);}};
    @Override public void onCreate(Bundle state){super.onCreate(state);repo=Repository.get(this);updater=Updater.get(this);custom=CustomBells.get(this);if(state!=null){page=state.getInt("page",0);chosenDay=state.getInt("day",-1);waitingInstallPermission=state.getBoolean("waitingInstallPermission",false);pendingAudio=state.getInt("pendingAudio",-1);}build();}
    @Override protected void onSaveInstanceState(Bundle out){out.putInt("page",page);out.putInt("day",chosenDay);out.putBoolean("waitingInstallPermission",waitingInstallPermission);out.putInt("pendingAudio",pendingAudio);super.onSaveInstanceState(out);}
    @Override protected void onResume(){
        super.onResume();resumed=true;BellService.appVisible=true;BellService.pickerOpen=false;repo.prefs.edit().remove(BellService.SUSPENDED).apply();repo.refresh(false);build();h.removeCallbacks(tick);h.post(tick);
        if(repo.prefs.getBoolean("monitor",false)&&!BellService.running)try{startForegroundService(new Intent(this,BellService.class));}catch(Exception ignored){}
        String oldVersion=repo.prefs.getString("seen_version","");
        if(!ReleaseFeed.VERSION.equals(oldVersion)){repo.prefs.edit().putString("seen_version",ReleaseFeed.VERSION).apply();
            ReleaseFeed.Version old=ReleaseFeed.Version.parse(oldVersion);
            if(old!=null&&ReleaseFeed.Version.parse(ReleaseFeed.VERSION).compareTo(old)>0)notice("Программа обновлена до версии "+ReleaseFeed.VERSION);
        }
        if(waitingInstallPermission){waitingInstallPermission=false;if(getPackageManager().canRequestPackageInstalls())installVerified();else notice("Разрешение на установку не выдано. APK сохранён.");}
        else if(page!=2&&repo.prefs.getBoolean("auto_updates",true)&&updater.autoDue()&&!updater.pending()&&!updater.busy)checkUpdates(false);
    }
    @Override protected void onPause(){resumed=false;BellService.appVisible=false;h.removeCallbacks(tick);BellAudio.get(this).stopPreview();super.onPause();}
    @Override protected void onDestroy(){
        // A genuine Activity finish also closes monitoring; configuration changes do not.
        if(isFinishing()&&!isChangingConfigurations()&&repo!=null)BellService.suspendTask(this);
        super.onDestroy();
    }
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    int color(String s){return Color.parseColor(s);}
    private void palette(){light=repo.isLight();bg=color(light?"#F1F4F9":"#101A2B");card=color(light?"#FFFFFF":"#1B2A40");ink=color(light?"#192E47":"#F3F7FD");muted=color(light?"#51667F":"#B4C4D8");accent=color(light?"#145DC2":"#76B7FF");}
    GradientDrawable rounded(int c,float radius){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(radius));return d;}
    TextView text(String s,int size,int c,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(c);t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));t.setGravity(Gravity.CENTER_VERTICAL);return t;}
    private TextView button(String s,Runnable action,boolean selected){TextView t=text(s,14,selected?Color.WHITE:ink,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(9),dp(10),dp(9),dp(10));t.setMinHeight(dp(44));t.setBackground(rounded(selected?0xFF1F68CF:card,12));t.setFocusable(true);t.setClickable(true);t.setOnClickListener(v->action.run());return t;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void add(LinearLayout p,View child,int height,int gap){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,height<0?height:dp(height));lp.bottomMargin=dp(gap);p.addView(child,lp);}
    private LinearLayout panel(){LinearLayout l=column();l.setBackground(rounded(card,16));l.setPadding(dp(16),dp(14),dp(16),dp(14));return l;}
    private void setPage(int index){if(index!=page)BellAudio.get(this).stopPreview();page=index;build();}
    private Drawable navIcon(int id,int color,int size){Drawable d=getDrawable(id).mutate();d.setTint(color);d.setBounds(0,0,dp(size),dp(size));return d;}
    private TextView centered(String s,int size,int c,boolean bold){TextView t=text(s,size,c,bold);t.setGravity(Gravity.CENTER);return t;}
    private void shadow(TextView t){t.setShadowLayer(dp(1.2f),0,dp(1),light?0x30556271:0xA0000000);}
    private void build(){
        int savedScroll=lastBuiltPage==page&&scroll!=null?scroll.getScrollY():0;lastBuiltPage=page;
        palette();indicator=null;homeTrack=null;next=null;source=null;headline=null;homeStatus=null;homeTimer=null;homeWarning=null;homeDetailsPanel=null;durationTime=null;lockState=null;nextPanel=null;nextDetails=null;startTime=null;endTime=null;soundButton=null;soundSwitch=null;pauseButton=null;shownSound=null;updateState=null;scroll=null;
        java.util.Arrays.fill(soundNames,null);
        if(page==2)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0);getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(card);
        root=column();root.setBackgroundColor(bg);root.setOnApplyWindowInsetsListener((v,in)->{v.setPadding(in.getSystemWindowInsetLeft(),in.getSystemWindowInsetTop(),in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());return in;});
        LinearLayout header=row();header.setPadding(dp(18),dp(10),dp(16),dp(10));
        LinearLayout heading=column();add(heading,text("Школьный звонок",23,ink,true),-2,3);headline=text(repo.schedule==null?SchoolProfile.NAME:repo.schedule.school,13,muted,false);add(heading,headline,-2,0);
        header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        soundButton=new ImageButton(this);soundButton.setBackground(rounded(card,12));soundButton.setScaleType(ImageView.ScaleType.CENTER);soundButton.setOnClickListener(v->toggleSound());soundButton.setOnLongClickListener(v->{pauseMenu();return true;});header.addView(soundButton,new LinearLayout.LayoutParams(dp(48),dp(48)));refreshSoundButton();
        root.addView(header);
        content=column();content.setPadding(dp(16),dp(4),dp(16),dp(12));
        if(page==2){
            root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
            indicator=new IndicatorView(this);content.addView(indicator,new LinearLayout.LayoutParams(-1,0,1));
        }else{
            scroll=new ScrollView(this);scroll.setFillViewport(true);
            int max=getResources().getConfiguration().screenWidthDp>620?dp(600):-1;
            android.widget.FrameLayout.LayoutParams box=new android.widget.FrameLayout.LayoutParams(max,-2,Gravity.CENTER_HORIZONTAL);
            scroll.addView(content,box);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
            if(page==0)home();else if(page==1)week();else settings();
        }
        LinearLayout nav=row();nav.setPadding(dp(5),dp(5),dp(5),dp(5));nav.setBackgroundColor(card);
        String[] labels={"Главная","Расписание","Индикатор","Настройки"};
        int[] icons={R.drawable.ic_nav_home,R.drawable.ic_nav_calendar,R.drawable.ic_nav_indicator,R.drawable.ic_nav_settings};
        for(int i=0;i<4;i++){final int k=i;int tint=i==page?accent:muted;TextView b=centered(labels[i],11,tint,i==page);
            b.setSingleLine(true);b.setEllipsize(TextUtils.TruncateAt.END);b.setCompoundDrawables(null,navIcon(icons[i],tint,22),null,null);b.setCompoundDrawablePadding(dp(3));b.setPadding(dp(1),dp(6),dp(1),dp(5));
            b.setBackground(rounded(i==page?(light?0xFFE1EDFF:0xFF253E5F):card,10));b.setFocusable(true);b.setClickable(true);b.setSelected(i==page);b.setOnClickListener(v->setPage(k));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(56),1);lp.setMargins(dp(1),0,dp(1),0);nav.addView(b,lp);}
        root.addView(nav);setContentView(root);root.requestApplyInsets();
        if(scroll!=null&&savedScroll>0){ScrollView target=scroll;target.post(()->target.scrollTo(0,savedScroll));}
        update();
    }
    private void refreshSoundButton(){
        boolean on=repo.prefs.getBoolean("sound",false),paused=repo.paused();
        boolean vibrate=repo.alertMode()==AlertPolicy.VIBRATION;
        String state=on+"|"+paused+"|"+vibrate;
        if(soundButton!=null&&!state.equals(shownSound)){shownSound=state;
            soundButton.setImageDrawable(navIcon(paused&&on?R.drawable.ic_pause:on?(vibrate?R.drawable.ic_vibrate:R.drawable.ic_sound_on):R.drawable.ic_sound_off,on&&!paused?accent:muted,24));
            soundButton.setContentDescription(paused?"Возобновить оповещения. Долгое нажатие: пауза":on?"Выключить оповещения. Долгое нажатие: пауза":"Включить оповещения");
        }
        if(soundSwitch!=null&&soundSwitch.isChecked()!=on){syncingSound=true;try{soundSwitch.setChecked(on);}finally{syncingSound=false;}}
        if(pauseButton!=null){
            String label=paused?"Возобновить · пауза до "+schoolTime(repo.prefs.getLong("pause_until",0),"dd.MM HH:mm"):"Временная пауза";
            if(!label.contentEquals(pauseButton.getText()))pauseButton.setText(label);
        }
    }
    private java.time.ZoneId schoolZone(){return repo.schedule==null?java.time.ZoneId.of(SchoolProfile.ZONE):repo.schedule.zone;}
    private String schoolTime(long millis,String format){return millis<=0?"—":java.time.Instant.ofEpochMilli(millis).atZone(schoolZone()).format(java.time.format.DateTimeFormatter.ofPattern(format,Locale.ROOT));}
    private void stopAlerts(){BellAudio.get(this).stop();BellVibration.stop(this);}
    private void resumeAlerts(){repo.prefs.edit().remove("pause_until").apply();refreshSoundButton();}
    private void setAlerts(boolean on){
        repo.prefs.edit().putBoolean("sound",on).remove("pause_until").apply();refreshSoundButton();
        if(!on){stopAlerts();return;}
        if(!repo.prefs.getBoolean("monitor",false))new AlertDialog.Builder(this,light?android.R.style.Theme_Material_Light_Dialog_Alert:android.R.style.Theme_Material_Dialog_Alert).setTitle("Оповещения").setMessage("Для подачи звонков необходимо включить фоновый режим.").setNegativeButton("Отмена",(d,w)->setAlerts(false)).setOnCancelListener(d->setAlerts(false)).setPositiveButton("Включить",(d,w)->setMonitoring(true)).show();
    }
    private void toggleSound(){if(repo.paused()&&repo.prefs.getBoolean("sound",false)){resumeAlerts();return;}setAlerts(!repo.prefs.getBoolean("sound",false));}
    private void pauseMenu(){
        if(!repo.prefs.getBoolean("sound",false)){notice("Сначала включите оповещения.");return;}
        if(repo.paused()){new AlertDialog.Builder(this,light?android.R.style.Theme_Material_Light_Dialog_Alert:android.R.style.Theme_Material_Dialog_Alert).setTitle("Оповещения на паузе").setMessage("До "+schoolTime(repo.prefs.getLong("pause_until",0),"dd.MM HH:mm")+" (время школы)").setPositiveButton("Возобновить",(d,w)->resumeAlerts()).setNegativeButton("Отмена",null).show();return;}
        Schedule m=repo.schedule;Schedule.Status st=m==null?null:m.status(repo.now());
        boolean active=st!=null&&st.active();
        String[] labels=active?new String[]{"На 30 минут","До конца текущего события","До завтра"}:new String[]{"На 30 минут","До завтра"};
        new AlertDialog.Builder(this,light?android.R.style.Theme_Material_Light_Dialog_Alert:android.R.style.Theme_Material_Dialog_Alert).setTitle("Пауза оповещений").setItems(labels,(d,which)->{
            int option=active?which:which==0?AlertPolicy.THIRTY:AlertPolicy.TOMORROW;
            long now=repo.now();Schedule fresh=repo.schedule;
            long until=AlertPolicy.until(now,fresh==null?null:fresh.status(now),schoolZone(),option);
            if(until<=now){notice("Текущее событие уже завершено.");return;}
            repo.prefs.edit().putLong("pause_until",until).apply();stopAlerts();refreshSoundButton();notice("Пауза до "+schoolTime(until,"HH:mm")+" (время школы)");
        }).setNegativeButton("Отмена",null).show();
    }
    private void selectSetting(String title,String key,String[] labels,int selected){
        new AlertDialog.Builder(this,light?android.R.style.Theme_Material_Light_Dialog_Alert:android.R.style.Theme_Material_Dialog_Alert).setTitle(title).setSingleChoiceItems(labels,Math.max(0,Math.min(labels.length-1,selected)),(d,w)->{
            repo.prefs.edit().putInt(key,w).apply();if("alert_mode".equals(key))stopAlerts();d.dismiss();build();BellWidget.updateAll(this);
        }).setNegativeButton("Отмена",null).show();
    }
    private void selectionButton(LinearLayout panel,String label,String key,String[] choices,int selected){
        int i=Math.max(0,Math.min(choices.length-1,selected));add(panel,button(label+": "+choices[i],()->selectSetting(label,key,choices,i),false),-2,5);
    }
    private void diagnostic(){
        Schedule m=repo.schedule;AlarmManager alarms=getSystemService(AlarmManager.class);
        PowerManager power=getSystemService(PowerManager.class);
        String exact=Build.VERSION.SDK_INT<31||alarms.canScheduleExactAlarms()?"разрешены":"не разрешены";
        String restricted=Build.VERSION.SDK_INT>=28&&getSystemService(ActivityManager.class).isBackgroundRestricted()?"да":"нет";
        String data="Фоновая служба: "+(BellService.running?"работает":"не запущена")+"\n"
            +"Последняя синхронизация (время школы): "+schoolTime(repo.fetched,"dd.MM.yyyy HH:mm:ss")+"\n"
            +"Расписание: "+(m==null?"не загружено":repo.fresh()?"актуальная локальная копия":"устарело")+"\n"
            +"Связь: "+(repo.error.isEmpty()?"нет ошибок":repo.error)+"\n"
            +"Точные будильники: "+exact+"\n"
            +"Уведомления: "+(LockNotifications.allowed(this)?"разрешены":"запрещены")+"\n"
            +"Ограничение фоновой работы Android: "+restricted+"\n"
            +"Оптимизация батареи: "+(power.isIgnoringBatteryOptimizations(getPackageName())?"не применяется":"может ограничивать фон")+"\n"
            +"Вибромотор: "+(BellVibration.available(this)?"доступен":"недоступен")+"\n"
            +"Звуки сайта: "+(m==null?0:audioCount(m))+"/3\n"
            +"Плавающее окно: "+(Settings.canDrawOverlays(this)?"разрешено":"не разрешено");
        new AlertDialog.Builder(this,light?android.R.style.Theme_Material_Light_Dialog_Alert:android.R.style.Theme_Material_Dialog_Alert).setTitle("Диагностика").setMessage(data).setPositiveButton("Закрыть",null).show();
    }
    private void journal(){
        new AlertDialog.Builder(this,light?android.R.style.Theme_Material_Light_Dialog_Alert:android.R.style.Theme_Material_Dialog_Alert).setTitle("Журнал звонков").setMessage(BellJournal.get(this).display())
            .setPositiveButton("Закрыть",null).setNeutralButton("Очистить",(d,w)->new AlertDialog.Builder(this,light?android.R.style.Theme_Material_Light_Dialog_Alert:android.R.style.Theme_Material_Dialog_Alert).setTitle("Очистить журнал?").setMessage("Записи будут удалены только с этого устройства.").setNegativeButton("Отмена",null).setPositiveButton("Очистить",(a,b)->{BellJournal.get(this).clear();notice("Журнал очищен");}).show()).show();
    }
    private void setMonitoring(boolean on){
        repo.prefs.edit().putBoolean("monitor",on).remove(BellService.SUSPENDED).apply();
        if(on){try{startForegroundService(new Intent(this,BellService.class));if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},5);}catch(Exception e){repo.prefs.edit().putBoolean("monitor",false).apply();notice("Не удалось включить службу.");}}
        else {BellService.cancelAlarms(this);stopService(new Intent(this,BellService.class));}
    }
    private void home(){
        LinearLayout p=panel();
        homeStatus=centered("Загрузка расписания",21,accent,true);shadow(homeStatus);add(p,homeStatus,-2,8);
        homeTimer=centered("",48,ink,true);homeTimer.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));shadow(homeTimer);add(p,homeTimer,-2,10);
        homeTrack=new ProgressTrackView(this);add(p,homeTrack,36,0);
        add(content,p,-2,12);

        // Independent current-event details card, above the next-event card.
        homeDetailsPanel=panel();
        LinearLayout homeTimes=row();
        durationTime=detailCard(homeTimes,"ДЛИТЕЛЬНОСТЬ:",true);
        startTime=detailCard(homeTimes,"НАЧАЛО:",false);
        endTime=detailCard(homeTimes,"ОКОНЧАНИЕ:",false);
        add(homeDetailsPanel,homeTimes,-2,0);
        add(content,homeDetailsPanel,-2,12);

        nextPanel=panel();add(nextPanel,text("Следующее событие",13,muted,false),-2,5);
        next=text("",19,ink,true);add(nextPanel,next,-2,4);nextDetails=text("",14,muted,false);add(nextPanel,nextDetails,-2,0);add(content,nextPanel,-2,8);
        // Only actionable offline status; no technical logs on the home screen.
        homeWarning=text("",13,muted,false);homeWarning.setPadding(dp(5),dp(4),dp(5),dp(4));homeWarning.setGravity(Gravity.CENTER);homeWarning.setOnClickListener(v->{repo.refresh(true);notice("Обновление расписания…");});add(content,homeWarning,-2,0);
    }
    private TextView detailCard(LinearLayout parent,String label,boolean first){
        LinearLayout tile=column();tile.setGravity(Gravity.CENTER);tile.setPadding(dp(4),dp(10),dp(4),dp(10));
        GradientDrawable surface=rounded(light?0xFFEFF5FC:0xFF263B55,12);surface.setStroke(dp(1),light?0xFFDCE6F2:0xFF354D6C);tile.setBackground(surface);
        TextView title=centered(label,10,muted,false);title.setSingleLine(true);title.setAutoSizeTextTypeUniformWithConfiguration(8,11,1,TypedValue.COMPLEX_UNIT_SP);add(tile,title,18,4);
        TextView value=centered("—",17,ink,true);value.setSingleLine(true);value.setAutoSizeTextTypeUniformWithConfiguration(12,17,1,TypedValue.COMPLEX_UNIT_SP);add(tile,value,24,0);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(!first)lp.leftMargin=dp(6);parent.addView(tile,lp);return value;
    }
    private void week(){
        Schedule m=repo.schedule;renderedRevision=m==null?Long.MIN_VALUE:m.revision;
        if(chosenDay<0)chosenDay=m==null?java.time.LocalDate.now(java.time.ZoneId.of(SchoolProfile.ZONE)).getDayOfWeek().getValue()-1:m.dayIndex(repo.now());
        LinearLayout tabs=row();String[] shortNames={"Пн","Вт","Ср","Чт","Пт","Сб","Вс"};
        for(int i=0;i<7;i++){final int k=i;TextView b=button(shortNames[i],()->{chosenDay=k;build();},chosenDay==i);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(43),1);lp.setMargins(dp(2),0,dp(2),0);tabs.addView(b,lp);}add(content,tabs,-2,12);
        add(content,text(Schedule.NAMES[chosenDay],22,ink,true),-2,10);
        if(m==null){add(content,text("Расписание ещё не получено",16,muted,false),-2,12);add(content,button("Обновить",()->repo.refresh(true),false),-2,4);return;}
        Schedule.Day d=m.days[chosenDay];List<Schedule.Slot> displayed=d.timetableSlots();if(displayed.isEmpty()){LinearLayout p=panel();add(p,text("Занятий нет",18,ink,true),-2,0);add(content,p,-2,10);}
        Schedule.Status active=m.status(repo.now());renderedActiveSlot=active.slot;renderedActiveDay=m.dayIndex(repo.now());
        for(Schedule.Slot s:displayed){boolean isCurrent=chosenDay==m.dayIndex(repo.now())&&active.slot==s;LinearLayout p=panel();if(isCurrent)p.setBackground(rounded(light?0xFFDBEAFF:0xFF234A74,16));
            LinearLayout a=row();TextView name=text(s.label(),s.kind.equals("lesson")?17:15,isCurrent?accent:s.kind.equals("lesson")?ink:muted,true);a.addView(name,new LinearLayout.LayoutParams(0,-2,1));TextView time=text(Schedule.hh(s.start)+" – "+Schedule.hh(s.end),16,ink,true);a.addView(time);add(p,a,-2,4);add(p,text(s.minutes()+" мин"+(isCurrent?" · Сейчас":""),13,muted,false),-2,0);add(content,p,-2,6);}
        source=text("",12,muted,false);add(content,source,-2,6);
    }
    private Switch settingSwitch(LinearLayout p,String label,String key,boolean def,Runnable change){
        Switch sw=new Switch(this);sw.setText(label);sw.setTextColor(ink);sw.setTextSize(15);sw.setPadding(0,dp(7),0,dp(7));sw.setChecked(repo.prefs.getBoolean(key,def));sw.setOnCheckedChangeListener((v,on)->{if("sound".equals(key)&&syncingSound)return;repo.prefs.edit().putBoolean(key,on).apply();if(change!=null)change.run();});add(p,sw,-2,4);return sw;
    }
    private void explain(LinearLayout l,String message){add(l,text(message,13,muted,false),-2,9);}
    private void choice(LinearLayout p,String label,String key,String[] options,int def){add(p,text(label,14,muted,true),-2,5);Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,options){@Override public View getView(int pos,View view,android.view.ViewGroup parent){TextView t=(TextView)super.getView(pos,view,parent);t.setTextColor(ink);return t;}};s.setAdapter(a);s.setSelection(Math.max(0,Math.min(options.length-1,repo.prefs.getInt(key,def))));s.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> v,View row,int pos,long id){repo.prefs.edit().putInt(key,pos).apply();}public void onNothingSelected(AdapterView<?> v){}});add(p,s,48,8);}
    private void settings(){
        LinearLayout p=panel();add(p,text("Работа в фоне",19,ink,true),-2,6);
        settingSwitch(p,"Фоновый режим","monitor",false,()->setMonitoring(repo.prefs.getBoolean("monitor",false)));
        settingSwitch(p,"Запуск после перезагрузки","boot",false,null);
        settingSwitch(p,"Прогресс на экране блокировки","lock_progress",true,()->{LockNotifications.ensure(this);if(repo.prefs.getBoolean("lock_progress",true))askNotifications();refreshLockState();});
        lockState=text("",13,muted,false);add(p,lockState,-2,7);
        explain(p,"Разрешите показ уведомлений на экране блокировки телефона.");
        add(p,button("Настройки уведомлений Android",()->openNotificationSettings(),false),-2,5);
        explain(p,"При сворачивании работают звонки и уведомления. Удаление приложения из списка последних задач завершает сеанс; повторное открытие возобновляет включённый фоновый режим. Для точных звонков разрешите будильники.");
        if(Build.VERSION.SDK_INT>=31){AlarmManager am=getSystemService(AlarmManager.class);add(p,button(am.canScheduleExactAlarms()?"Точные звонки разрешены":"Разрешить точные звонки",()->{try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){Toast.makeText(this,"Откройте настройки разрешений Android",Toast.LENGTH_LONG).show();}},false),-2,5);}
        add(content,p,-2,10);
        LinearLayout a=panel();add(a,text("Звуковые звонки",19,ink,true),-2,6);
        soundSwitch=settingSwitch(a,"Оповещения включены","sound",false,()->setAlerts(repo.prefs.getBoolean("sound",false)));
        selectionButton(a,"Способ оповещения","alert_mode",new String[]{"Звук","Вибрация"},repo.alertMode());
        pauseButton=button("Временная пауза",()->{if(repo.paused())resumeAlerts();else pauseMenu();},false);add(a,pauseButton,-2,5);
        explain(a,"Долгое нажатие значка оповещений на любой вкладке открывает меню паузы.");
        settingSwitch(a,"Предварительные","pre",true,null);
        settingSwitch(a,"Начало урока","main_start",repo.startAlert(),null);
        settingSwitch(a,"Окончание урока","main_end",repo.endAlert(),null);
        TextView volume=text("Громкость приложения: "+repo.prefs.getInt("volume",70)+"%",14,muted,false);add(a,volume,-2,4);
        SeekBar sb=new SeekBar(this);sb.setMax(100);sb.setProgress(repo.prefs.getInt("volume",70));sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean user){volume.setText("Громкость приложения: "+v+"%");if(user)repo.prefs.edit().putInt("volume",v).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});add(a,sb,40,6);
        for(int i=0;i<CustomBells.KEYS.length;i++)soundRow(a,i);
        explain(a,"Звонки можно выбрать с телефона. Файлы сохраняются внутри приложения, до 20 МБ и 2 минут каждый. Громкость зависит от системной громкости будильника.");
        add(content,a,-2,10);
        LinearLayout b=panel();add(b,text("Оформление",19,ink,true),-2,6);selectionButton(b,"Тема","theme",new String[]{"Тёмная","Светлая","Системная"},repo.theme());selectionButton(b,"Цвет урока","lesson_color",ProgressColors.NAMES,repo.prefs.getInt("lesson_color",0));selectionButton(b,"Цвет перемены","break_color",ProgressColors.NAMES,repo.prefs.getInt("break_color",0));choice(b,"Вид индикатора","indicator_style",new String[]{"Прогресс-бар","Часовой"},repo.indicatorStyle());
        settingSwitch(b,"Плавающий индикатор","overlay",false,()->{if(repo.prefs.getBoolean("overlay",false)&&!Settings.canDrawOverlays(this))try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}catch(Exception ignored){}});
        choice(b,"Положение плавающего окна","anchor",new String[]{"Сверху слева","Сверху справа","Снизу слева","Снизу справа"},1);
        TextView sc=text("Размер: "+repo.prefs.getInt("scale",100)+"%",14,muted,false);add(b,sc,-2,4);SeekBar size=new SeekBar(this);size.setMax(100);size.setProgress(repo.prefs.getInt("scale",100)-60);size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean user){sc.setText("Размер: "+(v+60)+"%");if(user)repo.prefs.edit().putInt("scale",v+60).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});add(b,size,40,6);
        explain(b,"Плавающее окно показывается только в учебное время и пропускает прикосновения. В меню виджетов Android доступны три формы: компактная, горизонтальная и часовая.");add(content,b,-2,10);
        LinearLayout diagnostics=panel();add(diagnostics,text("Диагностика",19,ink,true),-2,6);
        add(diagnostics,button("Состояние фоновой работы",()->diagnostic(),false),-2,5);
        add(diagnostics,button("Журнал звонков",()->journal(),false),-2,0);
        add(content,diagnostics,-2,10);
        updatePanel();
        LinearLayout c=panel();add(c,text("Источник расписания",18,ink,true),-2,4);add(c,text(Schedule.API,13,accent,false),-2,6);add(c,button("Открыть сайт",()->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(SchoolProfile.SITE))),false),-2,5);source=text("",12,muted,false);add(c,source,-2,6);add(c,button("Обновить расписание",()->{repo.refresh(true);notice("Запрос расписания отправлен");},false),-2,6);explain(c,"© Денис Юнин");add(content,c,-2,10);
    }
    private void soundRow(LinearLayout parent,int i){
        final String key=CustomBells.KEYS[i];
        View line=new View(this);line.setBackgroundColor(light?0xFFDCE3EB:0xFF31445C);add(parent,line,1,9);
        add(parent,text(CustomBells.LABELS[i],15,ink,true),-2,3);
        soundNames[i]=text(custom.description(key),13,muted,false);add(parent,soundNames[i],-2,6);
        LinearLayout buttons=row();TextView choose=button("Выбрать файл",()->chooseSound(i),false),play=button("Прослушать",()->previewSound(key),false);
        choose.setBackground(rounded(light?0xFFEAF1F9:0xFF283D56,10));play.setBackground(rounded(light?0xFFEAF1F9:0xFF283D56,10));choose.setTextSize(13);play.setTextSize(13);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.rightMargin=dp(3);buttons.addView(choose,lp);
        lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=dp(3);buttons.addView(play,lp);add(parent,buttons,-2,3);
        TextView restore=button("По умолчанию",()->{if(custom.selected(key)==null){notice("Уже используется звук сайта.");return;}BellAudio.get(this).stopPreview();custom.reset(key,error->soundResult(error,"Возвращён звук сайта"));},false);
        restore.setTextColor(accent);restore.setTextSize(12);add(parent,restore,-2,7);
    }
    private String audioPermission(){return Build.VERSION.SDK_INT>=33?Manifest.permission.READ_MEDIA_AUDIO:Manifest.permission.READ_EXTERNAL_STORAGE;}
    private void chooseSound(int i){
        if(custom.busy){notice("Дождитесь окончания обработки файла.");return;}
        if(i<0||i>=CustomBells.KEYS.length)return;
        if(checkSelfPermission(audioPermission())!=PackageManager.PERMISSION_GRANTED){
            new AlertDialog.Builder(this).setTitle("Аудиофайлы телефона").setMessage("Для списка звуков внутри программы разрешите чтение аудио. Файлы не отправляются в интернет. Можно отказаться и воспользоваться системным выбором файла.").setNegativeButton("Отмена",null).setNeutralButton("Проводник",(d,w)->chooseExternal(i)).setPositiveButton("Разрешить",(d,w)->{pendingAudio=i;requestPermissions(new String[]{audioPermission()},AUDIO_PERMISSION);}).show();
        }else showAudioPicker(i);
    }
    private void showAudioPicker(int i){
        if(isFinishing()||isDestroyed()||i<0||i>=CustomBells.KEYS.length)return;
        LinearLayout pane=column();pane.setPadding(dp(18),dp(8),dp(18),0);
        EditText search=new EditText(this);search.setSingleLine(true);search.setHint("Поиск по названию");add(pane,search,-2,6);
        TextView info=new TextView(this);info.setText("Загрузка списка аудио…");add(pane,info,-2,6);
        ListView list=new ListView(this);add(pane,list,Math.min(320,Math.max(120,getResources().getConfiguration().screenHeightDp/2)),0);
        final ArrayList<AudioCatalog.Entry> all=new ArrayList<>(),filtered=new ArrayList<>();
        ArrayAdapter<AudioCatalog.Entry> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,filtered);
        list.setAdapter(adapter);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(CustomBells.LABELS[i]).setView(pane).setNegativeButton("Отмена",null).setNeutralButton("Другой файл",(d,w)->chooseExternal(i)).create();
        Runnable filter=()->{
            String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
            filtered.clear();for(AudioCatalog.Entry e:all)if(e.name.toLowerCase(Locale.ROOT).contains(q))filtered.add(e);
            adapter.notifyDataSetChanged();info.setText(filtered.isEmpty()?"Аудиофайлы не найдены. Можно выбрать другой файл.":"Подходящие файлы: "+filtered.size());
        };
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){filter.run();}public void afterTextChanged(Editable e){}});
        list.setOnItemClickListener((parent,view,pos,id)->{AudioCatalog.Entry e=adapter.getItem(pos);if(e!=null){dialog.dismiss();importSound(i,e.uri);}});
        dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        new Thread(()->{
            List<AudioCatalog.Entry> result=null;String error=null;try{result=AudioCatalog.read(getApplicationContext());}catch(Exception e){error="Не удалось прочитать аудиотеку телефона.";}
            final List<AudioCatalog.Entry> found=result;final String msg=error;
            h.post(()->{if(!dialog.isShowing()||isDestroyed())return;if(msg!=null){info.setText(msg);return;}all.addAll(found);filter.run();});
        },"schoolbell-audio-picker").start();
    }
    private void chooseExternal(int i){
        if(custom.busy){notice("Дождитесь окончания обработки файла.");return;}
        Intent intent=new Intent(Intent.ACTION_GET_CONTENT);intent.setType("audio/*");intent.addCategory(Intent.CATEGORY_OPENABLE);intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        BellService.pickerOpen=true;
        try{startActivityForResult(Intent.createChooser(intent,"Выбрать аудиофайл"),100+i);}catch(Exception e){BellService.pickerOpen=false;notice("Не удалось открыть приложение выбора файла.");}
    }
    private void importSound(int i,Uri uri){
        if(i<0||i>=CustomBells.KEYS.length||uri==null)return;
        BellAudio.get(this).stopPreview();
        custom.importSound(CustomBells.KEYS[i],uri,error->soundResult(error,"Звук сохранён"));
        Toast.makeText(this,"Проверка аудиофайла…",Toast.LENGTH_SHORT).show();
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode>=100&&requestCode<100+CustomBells.KEYS.length){
            BellService.pickerOpen=false;
            if(resultCode==RESULT_OK&&data!=null&&data.getData()!=null)importSound(requestCode-100,data.getData());
        }
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==AUDIO_PERMISSION){
            int i=pendingAudio;pendingAudio=-1;
            if(i>=0&&results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)h.post(()->showAudioPicker(i));
            else if(i>=0)Toast.makeText(this,"Доступ к аудио не выдан. Можно выбрать файл через проводник.",Toast.LENGTH_LONG).show();
        }else if(code==5){
            refreshLockState();
        }
    }
    private void askNotifications(){
        LockNotifications.ensure(this);
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},5);
    }
    private void openNotificationSettings(){
        LockNotifications.ensure(this);
        try{
            Intent i=new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS);i.putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());i.putExtra(Settings.EXTRA_CHANNEL_ID,LockNotifications.LOCK);startActivity(i);
        }catch(Exception e){try{Intent i=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);i.putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());startActivity(i);}catch(Exception ignored){notice("Откройте настройки уведомлений телефона.");}}
    }
    private void refreshLockState(){
        if(lockState!=null){
            String value=LockNotifications.diagnosis(this,repo.prefs.getBoolean("monitor",false),BellService.running,repo.prefs.getBoolean("lock_progress",true));
            if(!value.contentEquals(lockState.getText()))lockState.setText(value);
        }
    }
    private void soundResult(String error,String success){
        if(isFinishing()||isDestroyed())return;refreshSoundNames();
        if(visible())Toast.makeText(this,error==null?success:error,Toast.LENGTH_LONG).show();
    }
    private void refreshSoundNames(){for(int i=0;i<soundNames.length;i++)if(soundNames[i]!=null){String label=custom.description(CustomBells.KEYS[i]);if(!label.contentEquals(soundNames[i].getText()))soundNames[i].setText(label);}}
    private void previewSound(String key){
        java.io.File file=repo.playback(repo.schedule,key);
        if(file==null){repo.refresh(true);notice("Звук сайта ещё не загружен.");return;}
        if(!BellAudio.get(this).preview(file)){notice("Сейчас воспроизводится звонок или аудиофайл недоступен.");}
    }
    private void updatePanel(){
        LinearLayout u=panel();add(u,text("Обновление программы",19,ink,true),-2,6);
        explain(u,"Версия "+ReleaseFeed.VERSION+" · GitHub Releases");
        settingSwitch(u,"Проверять при запуске (раз в сутки)","auto_updates",true,null);
        updateState=text(updater.status,13,muted,false);add(u,updateState,-2,8);
        add(u,button("Проверить обновления",()->checkUpdates(true),true),-2,6);
        add(u,button("Установить загруженное обновление",()->{if(updater.pending())installVerified();else notice("Нет загруженного обновления.");},false),-2,6);
        add(u,button("Открыть GitHub Releases",()->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(ReleaseFeed.RELEASES)));}catch(Exception e){notice("Не удалось открыть GitHub.");}},false),-2,0);
        add(content,u,-2,10);
    }
    private boolean visible(){return resumed&&!isFinishing()&&!isDestroyed();}
    private void notice(String message){if(visible())Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    private void updateError(String message){if(visible())new AlertDialog.Builder(this).setTitle("Обновление программы").setMessage(message).setPositiveButton("OK",null).show();}
    private void checkUpdates(boolean manual){
        if(updater.busy){if(manual)notice("Проверка или загрузка уже выполняется.");return;}
        updater.check((offer,error)->{
            if(!visible())return;
            if(error!=null){if(manual)updateError(error);return;}
            if(offer==null){if(manual)notice("Установлена актуальная версия либо новых Android-релизов нет.");return;}
            if(!manual&&page==2)return;
            new AlertDialog.Builder(this).setTitle("Доступна версия "+offer.version)
                .setMessage("Текущая версия: "+ReleaseFeed.VERSION+"\nРазмер APK: "+String.format(Locale.ROOT,"%.2f",offer.apk.size/1048576.0)+" МБ\nСкачать обновление с GitHub?")
                .setNegativeButton("Позже",null)
                .setPositiveButton("Скачать",(dialog,which)->downloadUpdate(offer)).show();
        });
    }
    private void downloadUpdate(ReleaseFeed.Offer offer){
        updater.download(offer,error->{
            if(!visible())return;
            if(error!=null){updateError(error);return;}
            new AlertDialog.Builder(this).setTitle("Обновление загружено")
                .setMessage("APK проверен. Android запросит подтверждение установки. Настройки приложения сохранятся.")
                .setNegativeButton("Позже",null).setPositiveButton("Установить",(d,w)->installVerified()).show();
        });notice("Загрузка обновления…");
    }
    private void installVerified(){
        if(!updater.pending()){notice("Нет загруженного обновления.");return;}
        updater.verifyPending(error->{
            if(!visible())return;
            if(error!=null){updateError(error);return;}
            if(!getPackageManager().canRequestPackageInstalls()){
                new AlertDialog.Builder(this).setTitle("Разрешение Android")
                    .setMessage("Для установки обновлений разрешите установку приложений из этого источника — «Школьный звонок». После возврата откроется системный установщик.")
                    .setNegativeButton("Отмена",null).setPositiveButton("Открыть настройки",(d,w)->{
                        waitingInstallPermission=true;try{startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));}catch(Exception e){waitingInstallPermission=false;updateError("Разрешение на установку недоступно.");}
                    }).show();return;
            }
            try{startActivity(updater.installIntent());}catch(Exception e){updateError("Не удалось открыть системный установщик. Проверьте ограничения Android.");}
        });
    }
    private int audioCount(Schedule m){int n=0;for(Schedule.Sound sound:m.sounds.values())if(repo.audio(sound)!=null)n++;return n;}
    private static boolean sameSlot(Schedule.Slot a,Schedule.Slot b){return a==b||(a!=null&&b!=null&&a.start==b.start&&a.end==b.end&&a.number==b.number&&a.kind.equals(b.kind));}
    private void update(){
        if(repo==null)return;if(light!=repo.isLight()){build();return;}if(updateState!=null)updateState.setText(updater.status+(updater.pending()?"\nГотово к установке":""));repo.refresh(false);Schedule m=repo.schedule;long now=repo.now();Schedule.Status s=m==null?null:m.status(now);
        if(headline!=null&&m!=null)headline.setText(m.school);
        if(indicator!=null)indicator.update(s,repo.indicatorStyle(),repo.isLight());
        if(homeStatus!=null){
            boolean active=s!=null&&s.active();
            homeStatus.setText(s==null?"Расписание ещё не получено":s.label);
            homeStatus.setTextColor(active&&("break".equals(s.kind)||"zero".equals(s.kind))?(light?0xFF0A8848:0xFF68E59E):active?accent:ink);
            homeTimer.setVisibility(active?View.VISIBLE:View.GONE);homeTrack.setVisibility(active?View.VISIBLE:View.GONE);homeDetailsPanel.setVisibility(active?View.VISIBLE:View.GONE);
            if(active){homeTimer.setText(s.timer());homeTimer.setTextColor(s.warn()?(light?0xFFB52029:0xFFFF777D):ink);homeTrack.update(s);HomeDetails details=new HomeDetails(s.slot);durationTime.setText(details.duration);startTime.setText(details.start);endTime.setText(details.end);}
            Schedule.Slot n=s==null?null:s.next;nextPanel.setVisibility(n==null?View.GONE:View.VISIBLE);
            if(n!=null){next.setText(n.label());next.setTextColor("lesson".equals(n.kind)?accent:light?0xFF0A8848:0xFF68E59E);nextDetails.setText(Schedule.hh(n.start)+" – "+Schedule.hh(n.end)+" · "+n.minutes()+" мин");}
            boolean offline=m==null&&!repo.error.isEmpty()||m!=null&&!repo.fresh();
            homeWarning.setVisibility(offline?View.VISIBLE:View.GONE);homeWarning.setText(m==null?"Нет связи · повторить":"Расписание может быть устаревшим · обновить");
        }
        refreshSoundButton();refreshSoundNames();refreshLockState();
        if(source!=null)source.setText(m==null?(repo.error.isEmpty()?"Ожидание расписания":repo.error):((repo.error.isEmpty()?"Расписание синхронизировано":"Локальная копия · "+repo.error)+"\nИзменено на сайте: "+m.modified+(page==3?"\nЗвуки сайта: "+audioCount(m)+"/3 · Свои: "+custom.count()+"/3":"")));
        if(page==1&&m!=null&&(renderedRevision!=m.revision||renderedActiveDay!=m.dayIndex(now)|| (chosenDay==m.dayIndex(now)&&!sameSlot(renderedActiveSlot,s.slot)))){build();return;}
        long e=SystemClock.elapsedRealtime();if(e-lastWidget>15000){lastWidget=e;BellWidget.updateAll(this);}
    }
}
