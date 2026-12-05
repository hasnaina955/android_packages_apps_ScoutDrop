package local.scout.drop;
import android.app.*; import android.os.*; import android.content.*; import android.widget.*;

public final class MainActivity extends Activity {
    private TextView state, stats; private Button alarms; private int taps;
    @Override public void onCreate(Bundle b) { super.onCreate(b); DropClient.init(this);
        java.util.ArrayList<String> missing=new java.util.ArrayList<>();
        for(String permission:new String[]{"android.permission.BLUETOOTH_ADVERTISE","android.permission.BLUETOOTH_CONNECT","android.permission.ACCESS_FINE_LOCATION","android.permission.NEARBY_WIFI_DEVICES","android.permission.POST_NOTIFICATIONS"}) if(checkSelfPermission(permission)!=android.content.pm.PackageManager.PERMISSION_GRANTED) missing.add(permission);
        if(!missing.isEmpty())requestPermissions(missing.toArray(new String[0]),1);
        LinearLayout l=new LinearLayout(this); l.setOrientation(1); ScrollView sv=new ScrollView(this); sv.addView(l); setContentView(sv); Insets.fit(this,sv,30);
        Switch master=new Switch(this); master.setText("Scout Drop enabled"); master.setChecked(DropService.prefs(this).getBoolean("enabled",true)); l.addView(master);
        master.setOnCheckedChangeListener((v,on)-> { DropService.prefs(this).edit().putBoolean("enabled",on).apply(); if(!on) DropService.command(this,DropService.RECEIVE_OFF); });
        EditText name=new EditText(this); name.setSingleLine(); name.setHint("Device name"); name.setText(DropService.deviceName(this)); l.addView(name);
        name.setOnFocusChangeListener((v,focus)-> { if(!focus) DropService.prefs(this).edit().putString("name",name.getText().toString()).apply(); });
        alarms=new Button(this); alarms.setText("Allow alarms and reminders"); l.addView(alarms);
        alarms.setOnClickListener(v->{if(Build.VERSION.SDK_INT>=31)startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:"+getPackageName())));});
        Button receive=new Button(this); receive.setText("Everyone for 10 minutes"); l.addView(receive); receive.setOnClickListener(v->{ android.bluetooth.BluetoothAdapter bt=getSystemService(android.bluetooth.BluetoothManager.class).getAdapter();
            // The Mac only looks for us after a Bluetooth LE advert, so receiving needs Bluetooth on.
            if(bt!=null && !bt.isEnabled()) { try { startActivity(new Intent(android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE)); } catch (SecurityException e) { state.setText("Turn on Bluetooth to receive"); } }
            DropService.command(this,DropService.RECEIVE_ON); });
        state=new TextView(this); l.addView(state); stats=new TextView(this); l.addView(stats);
        TextView version=new TextView(this); version.setText("Scout Drop 1.0"); version.setPadding(0,30,0,30); l.addView(version);
        version.setOnClickListener(v->{ if(++taps>=7) { taps=0; startActivity(new Intent(this,DeveloperActivity.class)); }});
    }
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){ public void run(){ refresh(); ui.postDelayed(this,2000); } };
    @Override public void onResume() { super.onResume();
        alarms.setVisibility(Build.VERSION.SDK_INT>=31 && !getSystemService(AlarmManager.class).canScheduleExactAlarms() ? android.view.View.VISIBLE : android.view.View.GONE);
        ui.removeCallbacks(tick); ui.post(tick); }
    @Override public void onPause() { ui.removeCallbacks(tick); super.onPause(); }
    /** Status and stats change while the screen is open (radio start, peers, transfers); poll them. */
    private void refresh() { state.setText(DropService.status);
        new Thread(()-> { DropClient.Result r=DropClient.run("stats"); runOnUiThread(()->stats.setText(r.ok()?summary(r.out):"Transfer statistics unavailable: "+r.err)); }).start(); }
    /** One readable line per fact instead of the daemon's raw stats JSON. */
    static String summary(String json) {
        try { org.json.JSONObject o=new org.json.JSONObject(json); StringBuilder b=new StringBuilder();
            boolean active=o.optString("driver").contains("active=1");
            b.append("Radio: ").append(active?"on":"off");
            if(!o.isNull("mode")) b.append(" (").append(o.optString("mode")).append(o.isNull("freq")?"":", "+o.opt("freq")+" MHz").append(')');
            b.append("\nNearby devices: ").append(o.optJSONArray("peers")==null?0:o.optJSONArray("peers").length());
            b.append("\nTransfers this session: ").append(o.optInt("transfers"));
            if(!o.isNull("last_transfer")) b.append("\nLast transfer: ").append(o.opt("last_transfer"));
            return b.toString();
        } catch (Exception e) { return json; } }
}
