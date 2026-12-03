package dev.wheelkeys.editor;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class MainActivity extends Activity {
    private static final int BG = Color.rgb(16,23,25), PANEL = Color.rgb(24,34,37),
        CARD = Color.rgb(31,43,46), LINE = Color.rgb(46,62,65), TEXT = Color.rgb(237,245,242),
        MUTED = Color.rgb(156,176,173), MINT = Color.rgb(117,225,191), GOLD = Color.rgb(246,200,124);
    private static final int IMPORT = 101, EXPORT = 102;
    private KeyConfig config;
    private int selected = 2;
    private boolean dirty = true, showAll, initialChecked, userEdited, baselineKnown;
    private byte[] baseline;
    private String filter = "", notice = "Your two confirmed buttons are ready. Save to activate.";
    private File target;
    private LinearLayout root, list, detail;
    private ScrollView listScroll;
    private TextView status, footerNote, listCount;
    private Button saveButton, allButton;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refreshList = () -> renderList();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        target = new File(Environment.getExternalStorageDirectory(), "keys/keys.txt");
        config = KeyConfig.preset();
        android.content.SharedPreferences p = getPreferences(MODE_PRIVATE);
        if (p.getBoolean("dirty", false) && p.contains("draft")) {
            try {
                config = KeyConfig.parse(p.getString("draft", ""));
                baselineKnown = p.getBoolean("baselineKnown", false);
                String b = p.getString("baseline", null);
                baseline = b == null ? null : android.util.Base64.decode(b, android.util.Base64.DEFAULT);
                userEdited = true;
                notice = "Unsaved draft restored.";
            } catch (Exception ignored) { p.edit().clear().apply(); }
        }
        if (state != null) {
            try {
                config = KeyConfig.parse(state.getString("config", config.serialize()));
                selected = state.getInt("selected", 2); dirty = state.getBoolean("dirty", true);
                showAll = state.getBoolean("showAll"); baseline = state.getByteArray("baseline");
                baselineKnown = state.getBoolean("baselineKnown"); initialChecked = state.getBoolean("initialChecked");
                userEdited = state.getBoolean("userEdited"); notice = state.getString("notice", notice);
            } catch (IOException ignored) {}
        }
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        buildUi();
    }
    @Override protected void onResume() {
        super.onResume();
        if (hasAccess() && !initialChecked) {
            initialChecked = true;
            if (!userEdited) {
                if (target.exists()) loadLive(false);
                else { baselineKnown = true; baseline = null; notice = "No live file yet. Your confirmed preset is ready to save."; }
            }
        }
        if (root != null) refreshStatus();
    }
    @Override protected void onPause() { super.onPause(); persistDraft(); }
    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("config", config.serialize()); b.putInt("selected", selected); b.putBoolean("dirty", dirty);
        b.putBoolean("showAll", showAll); b.putByteArray("baseline", baseline); b.putBoolean("baselineKnown", baselineKnown);
        b.putBoolean("initialChecked", initialChecked); b.putBoolean("userEdited", userEdited); b.putString("notice", notice);
    }
    private void persistDraft() {
        android.content.SharedPreferences.Editor e = getPreferences(MODE_PRIVATE).edit();
        e.putBoolean("dirty", dirty).putString("draft", config.serialize()).putBoolean("baselineKnown", baselineKnown);
        if (baseline == null) e.remove("baseline"); else e.putString("baseline", android.util.Base64.encodeToString(baseline, android.util.Base64.NO_WRAP));
        e.apply();
    }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h)); }
    private GradientDrawable shape(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke); return d;
    }
    private void surface(View v, int color, int stroke, int radius) { v.setBackground(shape(color, stroke, radius)); }
    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setFontFeatureSettings("kern"); return t;
    }
    private TextView label(String s) { TextView t = text(s, 11, MUTED); t.setLetterSpacing(.12f); t.setTypeface(null, Typeface.BOLD); return t; }
    private Button button(String s, boolean primary, Runnable click) {
        Button b = new Button(this); b.setText(s); b.setTextSize(14); b.setAllCaps(false);
        b.setTypeface(null, Typeface.BOLD); b.setTextColor(primary ? BG : TEXT);
        b.setPadding(dp(16), 0, dp(16), 0); b.setMinHeight(dp(48)); b.setMinimumHeight(dp(48));
        b.setMinWidth(0); b.setMinimumWidth(0); b.setStateListAnimator(null);
        b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x2275e1bf), shape(primary ? MINT : CARD, primary ? 0 : LINE, 12), null));
        b.setOnClickListener(v -> click.run()); return b;
    }
    private void gap(LinearLayout l, int h) { l.addView(new View(this), lp(1,h)); }
    private EditText input(String hint) {
        EditText e = new EditText(this); e.setSingleLine(); e.setTextColor(TEXT); e.setHintTextColor(MUTED);
        e.setTextSize(16); e.setPadding(dp(14), dp(10), dp(14), dp(10)); e.setHint(hint);
        surface(e, BG, LINE, 12); return e;
    }
    private void watch(EditText e, java.util.function.Consumer<String> callback) {
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) { callback.accept(s.toString()); }
            public void afterTextChanged(Editable e) {}
        });
    }
    private void buildUi() {
        boolean wide = getResources().getConfiguration().screenWidthDp >= 700;
        root = column(); root.setBackgroundColor(BG); root.setPadding(dp(wide ? 24 : 16), dp(12), dp(wide ? 24 : 16), dp(12));
        setContentView(root);
        LinearLayout header = row();
        WheelIcon wheel = new WheelIcon(this); header.addView(wheel, lp(38,38));
        LinearLayout title = column(); title.setPadding(dp(12),0,0,0);
        TextView heading = text("Wheel Keys", 25, TEXT); heading.setTypeface(null,Typeface.BOLD); title.addView(heading);
        title.addView(text("YOUR BUTTONS. YOUR SHORTCUTS.",10,MUTED));
        header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        header.addView(button("Files  ⋮", false, this::fileMenu),lp(100,46));
        root.addView(header,lp(-1,52)); gap(root,12);

        LinearLayout body = new LinearLayout(this); body.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout left = column(); surface(left,PANEL,0,18); left.setPadding(dp(16),dp(10),dp(16),dp(8));
        LinearLayout leftHeading = row(); listCount = label("BUTTON SLOTS");
        leftHeading.addView(listCount,new LinearLayout.LayoutParams(0,-2,1));
        leftHeading.addView(button("+ Add",false,this::addSlot),lp(82,46));
        left.addView(leftHeading,lp(-1,46)); gap(left,8);
        LinearLayout searchRow = row(); EditText search = input("Find a button…"); search.setText(filter);
        searchRow.addView(search,new LinearLayout.LayoutParams(0,dp(46),1));
        allButton = button(showAll ? "Named" : "All 88",false,() -> { showAll=!showAll; allButton.setText(showAll?"Named":"All 88"); renderList(); });
        LinearLayout.LayoutParams ap = lp(78,46); ap.leftMargin=dp(8); searchRow.addView(allButton,ap); left.addView(searchRow);
        watch(search,s -> {filter=s;renderList();}); gap(left,8);
        listScroll = new ScrollView(this); listScroll.setFillViewport(true); list = column(); listScroll.addView(list);
        left.addView(listScroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout.LayoutParams leftParams = wide ? new LinearLayout.LayoutParams(0,-1,.43f) : lp(-1,260);
        body.addView(left,leftParams);
        View gutter = new View(this); body.addView(gutter,wide?lp(16,1):lp(1,12));
        ScrollView detailScroll = new ScrollView(this); detailScroll.setFillViewport(true); surface(detailScroll,PANEL,0,18);
        detail = column(); detail.setPadding(dp(22),dp(20),dp(22),dp(20)); detailScroll.addView(detail);
        body.addView(detailScroll,wide?new LinearLayout.LayoutParams(0,-1,.57f):new LinearLayout.LayoutParams(-1,0,1));

        gap(root,12); LinearLayout footer = row();
        LinearLayout feedback = column(); status = label(""); feedback.addView(status);
        footerNote=text("",12,MUTED); footerNote.setMaxLines(2); feedback.addView(footerNote);
        feedback.setPadding(0,0,dp(10),0); footer.addView(feedback,new LinearLayout.LayoutParams(0,-2,1));
        saveButton=button("Save to head unit",true,this::saveLive); footer.addView(saveButton,lp(wide?200:160,54));
        root.addView(footer,lp(-1,62));
        renderList(); renderDetail(); refreshStatus();
    }
    private void refreshStatus() {
        status.setText(dirty ? "DRAFT  ·  NOT SAVED" : "LIVE FILE  ·  SAVED"); status.setTextColor(dirty?GOLD:MINT);
        if (!hasAccess()) footerNote.setText("File access needed to save directly. Import / export is also available.");
        else footerNote.setText(notice);
        saveButton.setText(hasAccess()?"Save to head unit":"Enable file access");
    }
    private void renderList() {
        if (list == null) return;
        list.removeAllViews(); listCount.setText("BUTTON SLOTS  /  " + config.namedCount());
        int shown=0;
        for (int i=0;i<88;i++) {
            if (!showAll && !config.visible(i)) continue;
            String hay=(config.title(i)+" "+i+" "+Actions.name(config.actions[i])).toLowerCase(Locale.ROOT);
            if (!hay.contains(filter.toLowerCase(Locale.ROOT))) continue;
            final int id=i; shown++;
            LinearLayout card=row(); card.setPadding(dp(12),dp(10),dp(12),dp(10));
            surface(card,i==selected?Color.rgb(33,60,53):CARD,i==selected?MINT:LINE,13);
            TextView badge=text(String.format(Locale.ROOT,"%02d",i),17,i==selected?MINT:MUTED); badge.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);
            badge.setGravity(Gravity.CENTER); surface(badge,BG,0,10); card.addView(badge,lp(40,40));
            LinearLayout texts=column(); texts.setPadding(dp(12),0,0,0);
            TextView name=text(config.title(i),17,TEXT); name.setTypeface(null,Typeface.BOLD); name.setMaxLines(1); name.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(name); TextView action=text(Actions.name(config.actions[i])+"  ·  "+config.actions[i],13,i==selected?MINT:MUTED);
            action.setMaxLines(1); action.setEllipsize(TextUtils.TruncateAt.END); texts.addView(action);
            card.addView(texts,new LinearLayout.LayoutParams(0,-2,1));
            card.addView(text("›",26,MUTED),lp(18,-2));
            card.setContentDescription("Input "+i+", "+config.title(i)+", "+Actions.name(config.actions[i]));
            card.setOnClickListener(v->{hideKeyboard();selected=id;renderList();renderDetail();});
            LinearLayout.LayoutParams cp=lp(-1,-2);cp.bottomMargin=dp(8);list.addView(card,cp);
        }
        if (shown==0) { TextView empty=text(showAll?"No matching inputs.":"Add a button slot, or tap All 88 to browse inputs.",15,MUTED); empty.setPadding(dp(8),dp(20),dp(8),dp(20));list.addView(empty); }
    }
    private void renderDetail() {
        detail.removeAllViews(); final int id=selected;
        boolean compact=getResources().getConfiguration().screenHeightDp<600;
        LinearLayout top=row(); TextView tag=label("INPUT " + String.format(Locale.ROOT,"%02d",id));tag.setTextColor(MINT);
        top.addView(tag,new LinearLayout.LayoutParams(0,-2,1)); top.addView(text("LINE "+(id+1)+" OF 88",11,MUTED)); detail.addView(top);
        if(!compact){gap(detail,12);TextView h=text("Make this button yours.",25,TEXT);h.setTypeface(null,Typeface.BOLD);detail.addView(h);gap(detail,6);detail.addView(text("Give it a name, then choose what a press should do.",14,MUTED));}
        gap(detail,compact?12:18); detail.addView(label("BUTTON NAME")); gap(detail,compact?4:7);
        EditText name=input("e.g. Joker, wheel skip, voice"); name.setText(config.names[id]);name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(60)});
        detail.addView(name,lp(-1,compact?46:52));
        watch(name,s->{config.names[id]=KeyConfig.cleanName(s);changed();handler.removeCallbacks(refreshList);handler.postDelayed(refreshList,250);});
        gap(detail,compact?12:18); detail.addView(label("ON PRESS")); gap(detail,compact?4:7);
        LinearLayout action=row();action.setPadding(dp(16),dp(13),dp(14),dp(13));surface(action,BG,LINE,12);
        LinearLayout actionTexts=column(); TextView an=text(Actions.name(config.actions[id]),21,MINT);an.setTypeface(null,Typeface.BOLD);actionTexts.addView(an);
        actionTexts.addView(text("Action "+config.actions[id]+"  ·  Tap to change",12,MUTED));action.addView(actionTexts,new LinearLayout.LayoutParams(0,-2,1));action.addView(text("⌄",24,MINT));
        action.setContentDescription("Choose action for input "+id);action.setOnClickListener(v->chooseAction()); detail.addView(action,lp(-1,-2));
        gap(detail,10);detail.addView(text(Actions.note(config.actions[id]),13,MUTED));
        gap(detail,18);detail.addView(label("QUICK PICKS"));gap(detail,8);
        LinearLayout quick=row(); int[] ids={3,16,12};String[] titles={"Skip song","Play / pause","Mute"};
        for(int j=0;j<ids.length;j++){final int a=ids[j];Button b=button(titles[j],config.actions[id]==a,()->setAction(a));b.setTextSize(12);b.setPadding(dp(6),0,dp(6),0);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(46),1);if(j>0)p.leftMargin=dp(6);quick.addView(b,p);}detail.addView(quick);
        gap(detail,18);LinearLayout info=column();info.setPadding(dp(14),dp(12),dp(14),dp(12));surface(info,BG,0,12);
        info.addView(label("FILE PREVIEW"));gap(info,5);
        TextView preview=text(config.actions[id]+": "+config.title(id)+" -> "+Actions.name(config.actions[id]),13,MUTED);preview.setTypeface(Typeface.MONOSPACE);info.addView(preview);
        detail.addView(info);gap(detail,12);
        Button reset=button("Reset this slot to original",false,()->new AlertDialog.Builder(this).setTitle("Reset input "+id+"?").setMessage("Restore its original action and remove its custom name. Save to apply the change.").setNegativeButton("Cancel",null).setPositiveButton("Reset",(d,w)->{config.actions[id]=id;config.names[id]="";changed();renderList();renderDetail();}).show());
        detail.addView(reset,lp(-1,48));
    }
    private void changed() { dirty=true;userEdited=true;notice="Unsaved changes · "+config.changedCount()+" remapped inputs";refreshStatus();persistDraft(); }
    private void setAction(int id) { hideKeyboard();config.actions[selected]=id;changed();renderList();renderDetail(); }
    private void hideKeyboard() { ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);root.clearFocus(); }
    private void chooseAction() {
        hideKeyboard(); LinearLayout box=column();box.setPadding(dp(20),dp(6),dp(20),0);
        EditText search=input("Search actions or enter an ID");box.addView(search,lp(-1,50));gap(box,10);
        ScrollView scroll=new ScrollView(this);LinearLayout results=column();scroll.addView(results);box.addView(scroll,lp(-1,Math.min(360,getResources().getConfiguration().screenHeightDp-190)));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Choose an action").setView(box).setNegativeButton("Cancel",null).create();
        Runnable fill=()->{results.removeAllViews();String q=search.getText().toString().toLowerCase(Locale.ROOT).trim();
            for(int i=-1;i<88;i++){final int a=i;String n=Actions.name(i);if(!(n.toLowerCase(Locale.ROOT)+" "+i).contains(q))continue;
                Button b=button(i+"   ·   "+n+(config.actions[selected]==i?"   ✓":""),false,()->{dialog.dismiss();setAction(a);});b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);LinearLayout.LayoutParams p=lp(-1,52);p.bottomMargin=dp(5);results.addView(b,p);}
        };watch(search,s->fill.run());fill.run();dialog.show();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }
    private void addSlot() {
        LinearLayout box=column();box.setPadding(dp(24),dp(8),dp(24),0);
        box.addView(text("Use the incoming CAN action ID you identified. This app edits mappings; it does not detect physical presses.",14,MUTED));gap(box,12);
        EditText id=input("Input ID · 0–87");id.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);box.addView(id,lp(-1,52));gap(box,10);
        EditText name=input("Button name");box.addView(name,lp(-1,52));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Add a button slot").setView(box).setNegativeButton("Cancel",null).setPositiveButton("Add",null).create();dialog.show();
        dialog.getButton(-1).setOnClickListener(v->{int n;try{n=Integer.parseInt(id.getText().toString());}catch(Exception e){id.setError("Enter an ID from 0 to 87");return;}if(n<0||n>87){id.setError("Use 0–87");return;}
            selected=n;String s=KeyConfig.cleanName(name.getText().toString());config.names[n]=s.isEmpty()?Actions.source(n):s;filter="";changed();dialog.dismiss();hideKeyboard();buildUi();});
    }
    private void fileMenu() {
        String[] options={"Load live keys.txt","Import a file…","Export a copy…","Restore last backup","Use your confirmed preset","Start with original mappings","How it works"};
        new AlertDialog.Builder(this).setTitle("Files & presets").setItems(options,(d,i)->{
            switch(i){
                case 0: discardThen(()->loadLive(true));break;
                case 1: discardThen(this::importFile);break;
                case 2: exportFile();break;
                case 3: discardThen(this::restoreBackup);break;
                case 4: discardThen(()->{config=KeyConfig.preset();selected=2;changed();renderList();renderDetail();});break;
                case 5: discardThen(()->{config=new KeyConfig();selected=0;showAll=true;changed();buildUi();});break;
                case 6: help();break;
            }
        }).show();
    }
    private void discardThen(Runnable r) {
        if(!dirty){r.run();return;}
        new AlertDialog.Builder(this).setTitle("Replace this draft?").setMessage("Your unsaved edits will be replaced. Export a copy first if you want to keep them.").setNegativeButton("Keep editing",null).setPositiveButton("Continue",(d,w)->r.run()).show();
    }
    private boolean hasAccess() {
        return Build.VERSION.SDK_INT>=30 ? Environment.isExternalStorageManager() : checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)==PackageManager.PERMISSION_GRANTED;
    }
    private void requestAccess() {
        if(Build.VERSION.SDK_INT>=30){
            try{startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+getPackageName())));}
            catch(ActivityNotFoundException e){try{startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));}catch(Exception x){error("File access", "This firmware hides the file-access settings. Use Files → Export a copy and choose /sdcard/keys/keys.txt.");}}
        }else requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE,Manifest.permission.READ_EXTERNAL_STORAGE},10);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==10){if(hasAccess()&&!initialChecked){initialChecked=true;if(!userEdited&&target.exists())loadLive(false);}refreshStatus();}}
    private void loadLive(boolean notify) {
        if(!hasAccess()){requestAccess();return;}
        try{
            if(!target.exists())throw new IOException("There is no live keys.txt yet. Save your draft to create it.");
            byte[] b=KeyFiles.read(target);KeyConfig loaded=KeyConfig.parse(KeyFiles.text(b));config=loaded;baseline=b;baselineKnown=true;
            dirty=false;userEdited=false;notice="Loaded /sdcard/keys/keys.txt · all 88 entries";pickVisible();persistDraft();renderList();renderDetail();refreshStatus();
        }catch(Exception e){notice="Live file could not be loaded.";refreshStatus();error("Cannot load keys.txt",e.getMessage());}
    }
    private void pickVisible(){for(int i=0;i<88;i++)if(config.visible(i)){selected=i;return;}selected=0;showAll=true;allButton.setText("Named");}
    private void saveLive() {
        hideKeyboard();if(!hasAccess()){requestAccess();return;}
        if(!dirty){Toast.makeText(this,"Already saved",Toast.LENGTH_SHORT).show();return;}
        try{
            if(!baselineKnown){if(target.exists())throw new IOException("Load the existing live file first using Files → Load live keys.txt. Export this draft if you want to keep it.");baseline=null;baselineKnown=true;}
            String serialized=config.serialize();KeyFiles.save(target,baseline,serialized);baseline=serialized.getBytes(StandardCharsets.UTF_8);
            dirty=false;userEdited=false;notice="Saved all 88 entries · applies on the next button press";persistDraft();refreshStatus();
            Toast.makeText(this,"Saved to /sdcard/keys/keys.txt",Toast.LENGTH_LONG).show();
        }catch(Exception e){error("Could not save",e.getMessage());}
    }
    private void importFile(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        try{startActivityForResult(i,IMPORT);}catch(ActivityNotFoundException e){error("File picker unavailable","Copy the file to /sdcard/keys/keys.txt, then choose Load live keys.txt.");}
    }
    private void exportFile(){
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(Intent.EXTRA_TITLE,"keys.txt");
        try{startActivityForResult(i,EXPORT);}catch(ActivityNotFoundException e){error("File picker unavailable","Grant file access and use Save to head unit.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();
        try{
            if(request==IMPORT){
                KeyConfig loaded;try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Cannot open file.");loaded=KeyConfig.parse(KeyFiles.text(KeyFiles.read(in)));}
                config=loaded;pickVisible();changed();notice="Imported into draft. Save to head unit to apply.";renderList();renderDetail();refreshStatus();
            }else if(request==EXPORT){
                String serialized=config.serialize();KeyConfig.parse(serialized);
                try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException("Cannot write file.");out.write(serialized.getBytes(StandardCharsets.UTF_8));}
                notice="Exported copy. The live mapping is unchanged unless you chose its exact path.";refreshStatus();Toast.makeText(this,"Exported all 88 entries",Toast.LENGTH_LONG).show();
            }
        }catch(Exception e){error("File operation failed",e.getMessage());}
    }
    private void restoreBackup(){
        if(!hasAccess()){requestAccess();return;}
        try{
            File backup=KeyFiles.backupFile(target);if(!backup.exists())throw new IOException("No keys.txt.bak found. A backup is created when an existing live file is saved.");
            config=KeyConfig.parse(KeyFiles.text(KeyFiles.read(backup)));
            baseline=target.exists()?KeyFiles.read(target):null;baselineKnown=true;pickVisible();changed();notice="Backup loaded into draft. Save to restore it.";renderList();renderDetail();refreshStatus();
        }catch(Exception e){error("Cannot restore backup",e.getMessage());}
    }
    private void help(){
        new AlertDialog.Builder(this).setTitle("A shortcut for every button").setMessage(
            "1. Add a slot using the button's incoming CAN action ID.\n2. Name it and choose an action.\n3. Save to head unit. Changes apply on the next press.\n\nYour confirmed setup:\nJoker · input 2 → action 3\nSteering skip · input 26 → action 3\n\nThe file always contains 88 entries in input-ID order. The number before ':' is the destination action. Names are comments.\n\nAction 3 skips songs on your device, although its firmware name is Previous. These IDs are not Android keycodes.\n\nSave path: /sdcard/keys/keys.txt\nBackup: /sdcard/keys/keys.txt.bak\n\nAll-files access is used only to read and save this configuration and its backup. No network access or root is required. Export can also use Android's file picker.\n\nThis editor does not detect CAN button presses or configure long presses.")
            .setPositiveButton("Got it",null).show();
    }
    private void error(String title,String message){new AlertDialog.Builder(this).setTitle(title).setMessage(message==null?"An unexpected error occurred.":message).setPositiveButton("OK",null).show();}
    private final class WheelIcon extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        WheelIcon(Context c){super(c);setContentDescription("Wheel Keys");}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float size=Math.min(getWidth(),getHeight()),mid=size/2,r=size*.38f;p.setColor(MINT);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2.5f));p.setStrokeCap(Paint.Cap.ROUND);c.drawCircle(mid,mid,r,p);c.drawLine(mid-r,mid-4,mid-6,mid+1,p);c.drawLine(mid+r,mid-4,mid+6,mid+1,p);c.drawLine(mid,mid+6,mid,mid+r,p);p.setStyle(Paint.Style.FILL);c.drawRoundRect(mid-6,mid-6,mid+6,mid+6,3,3,p);}
    }
}
