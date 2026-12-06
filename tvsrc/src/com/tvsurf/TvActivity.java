package com.tvsurf;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.VpnService;
import android.os.Bundle;
import android.os.Handler;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import mobile.Mobile;
import us.ultrasurf.mobile.ultrasurf.UltraVpnService;

/** Remote-friendly landscape screen for Android TV. */
public class TvActivity extends Activity {
    private static final int REQ_VPN = 71;
    private final Handler h = new Handler();
    private TextView status, detail, hint;
    private Button toggle, serverBtn;
    private static final String[] CODES = {"XX","US","AR","AU","AT","BE","BH","BG","BR","KH","CA","CL","CO","CZ","DK","EE","FI","FR","DE","GR","HK","HU","IN","IS","ID","IQ","IE","IL","IT","JP","KZ","LV","LT","MY","MM","MX","MD","NP","NL","NO","OM","PK","PH","PL","PT","QA","RO","RU","SA","RS","SG","SK","ZA","KR","ES","SE","CH","TH","TR","UA","AE","GB","VN"};
    private boolean pendingConnect;
    private long connectingSince;

    private final Runnable tick = new Runnable() {
        @Override public void run() { refresh(); h.postDelayed(this, 1000); }
    };

    private int dp(int v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.rgb(16, 20, 32));
        root.setPadding(dp(48), dp(32), dp(48), dp(32));

        TextView title = text("Ultrasurf VPN", 34, Color.WHITE, true);
        status = text("", 48, Color.WHITE, true);
        detail = text("", 22, Color.rgb(170, 180, 200), false);
        hint = text("Press OK on the remote to connect. You can leave this app; the VPN stays on.", 18, Color.rgb(120, 130, 150), false);

        toggle = new Button(this);
        toggle.setAllCaps(false);
        toggle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        toggle.setTextColor(Color.WHITE);
        toggle.setFocusable(true);
        toggle.setFocusableInTouchMode(true);
        toggle.setBackground(buttonBg());
        toggle.setPadding(dp(40), dp(16), dp(40), dp(16));
        toggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onToggle(); }
        });

        serverBtn = new Button(this);
        serverBtn.setAllCaps(false);
        serverBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        serverBtn.setTextColor(Color.WHITE);
        serverBtn.setFocusable(true);
        serverBtn.setFocusableInTouchMode(true);
        serverBtn.setBackground(buttonBg());
        serverBtn.setPadding(dp(40), dp(12), dp(40), dp(12));
        serverBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showServers(); }
        });
        root.addView(title, lp(0, 0, 0, 24));
        root.addView(status, lp(0, 0, 0, 12));
        root.addView(detail, lp(0, 0, 0, 36));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(420), ViewGroup.LayoutParams.WRAP_CONTENT);
        bl.bottomMargin = dp(36);
        root.addView(toggle, bl);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(dp(420), ViewGroup.LayoutParams.WRAP_CONTENT);
        sl.bottomMargin = dp(28);
        root.addView(serverBtn, sl);
        root.addView(hint, lp(0, 0, 0, 0));
        setContentView(root);
        toggle.requestFocus();
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout.LayoutParams lp(int l, int t, int r, int bDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = dp(bDp);
        return p;
    }

    private StateListDrawable buttonBg() {
        StateListDrawable sl = new StateListDrawable();
        GradientDrawable focused = new GradientDrawable();
        focused.setColor(Color.rgb(0, 140, 255));
        focused.setCornerRadius(dp(14));
        focused.setStroke(dp(5), Color.WHITE);
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(Color.rgb(45, 55, 80));
        normal.setCornerRadius(dp(14));
        normal.setStroke(dp(2), Color.rgb(90, 100, 130));
        sl.addState(new int[]{android.R.attr.state_focused}, focused);
        sl.addState(new int[]{android.R.attr.state_pressed}, focused);
        sl.addState(new int[]{}, normal);
        return sl;
    }

    @Override protected void onResume() { super.onResume(); h.post(tick); }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(tick); }

    private void onToggle() {
        if (UltraVpnService.C) {
            pendingConnect = false;
            UltraVpnService.c();
            toggle.setEnabled(false);
            status.setText("Disconnecting…");
            h.postDelayed(new Runnable() { @Override public void run() { toggle.setEnabled(true); refresh(); } }, 2500);
            return;
        }
        try {
            Intent prep = VpnService.prepare(this);
            if (prep != null) {
                startActivityForResult(prep, REQ_VPN);
            } else {
                startVpn();
            }
        } catch (Exception e) {
            Toast.makeText(this, "VPN permission screen is not available on this TV", Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_VPN) {
            if (res == RESULT_OK) startVpn();
            else Toast.makeText(this, "VPN permission was not granted", Toast.LENGTH_LONG).show();
        }
    }

    private String countryName(String code) {
        if ("XX".equals(code)) return "Automatic (best available)";
        return new Locale("", code).getDisplayCountry(Locale.ENGLISH);
    }

    private boolean isFree(String code) { return "XX".equals(code) || "US".equals(code); }

    private String currentName() {
        String e = UltraVpnService.E;
        if (e == null || e.length() == 0) return "Automatic (best available)";
        return countryName(e);
    }

    private void showServers() {
        final List<String> codes = new ArrayList<String>();
        for (int i = 2; i < CODES.length; i++) codes.add(CODES[i]);
        Collections.sort(codes, new Comparator<String>() {
            @Override public int compare(String a, String b) { return countryName(a).compareTo(countryName(b)); }
        });
        codes.add(0, "US");
        codes.add(0, "XX");
        final String[] labels = new String[codes.size()];
        int checked = 0;
        String cur = UltraVpnService.E == null || UltraVpnService.E.length() == 0 ? "XX" : UltraVpnService.E;
        for (int i = 0; i < labels.length; i++) {
            String c = codes.get(i);
            labels[i] = countryName(c) + (isFree(c) || UltraVpnService.D ? "" : "   (Premium)");
            if (c.equals(cur)) checked = i;
        }
        AlertDialog d = new AlertDialog.Builder(this)
            .setTitle("Choose server location")
            .setSingleChoiceItems(labels, checked, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dlg, int which) {
                    String c = codes.get(which);
                    if (!isFree(c) && !UltraVpnService.D) {
                        Toast.makeText(TvActivity.this, countryName(c) + " is a Premium location in the original app and is not unlocked here", Toast.LENGTH_LONG).show();
                        return;
                    }
                    dlg.dismiss();
                    applyCountry(c);
                }
            })
            .setNegativeButton("Cancel", null)
            .create();
        d.show();
        d.getListView().setSelection(checked);
    }

    private void applyCountry(String c) {
        UltraVpnService.E = c;
        UltraVpnService.F = countryName(c);
        try {
            SharedPreferences.Editor ed = getSharedPreferences("MySharedPreference", 0).edit();
            ed.putString("Country", UltraVpnService.E);
            ed.putString("CountryLong", UltraVpnService.F);
            ed.apply();
        } catch (Exception ignored) {}
        if (UltraVpnService.C) {
            Toast.makeText(this, "Switching to " + countryName(c) + "…", Toast.LENGTH_SHORT).show();
            try { Mobile.stop(); } catch (Throwable ignored) {}
        }
        refresh();
    }

    private void startVpn() {
        if (UltraVpnService.G == null) UltraVpnService.G = "";
        if (UltraVpnService.H == null) UltraVpnService.H = "";
        if (UltraVpnService.I == null) UltraVpnService.I = "";
        if (UltraVpnService.J == null) UltraVpnService.J = "";
        if (UltraVpnService.K == null) UltraVpnService.K = "";
        if (UltraVpnService.E == null) UltraVpnService.E = "";
        if (UltraVpnService.F == null) UltraVpnService.F = "";
        connectingSince = System.currentTimeMillis();
        try {
            startService(new Intent(this, UltraVpnService.class));
        } catch (Exception e) {
            Toast.makeText(this, "Could not start VPN: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        refresh();
    }

    private void refresh() {
        serverBtn.setText("Server: " + currentName() + "  \u25BE");
        boolean running = UltraVpnService.C;
        long state = 0;
        try { state = Mobile.connState(); } catch (Throwable ignored) {}
        if (!running) {
            status.setText("Disconnected");
            status.setTextColor(Color.rgb(255, 120, 120));
            detail.setText("Not protected");
            toggle.setText("Connect");
            hint.setText("Press OK on the remote to connect. You can leave this app; the VPN stays on.");
        } else if (state == 2) {
            status.setText("Connected");
            status.setTextColor(Color.rgb(90, 220, 130));
            String up = null, down = null;
            try { up = Mobile.getUp(); down = Mobile.getDown(); } catch (Throwable ignored) {}
            String srv = currentName();
            detail.setText("Server: " + srv + (up != null ? "    ▲ " + up : "") + (down != null ? "    ▼ " + down : ""));
            toggle.setText("Disconnect");
            hint.setText("Press HOME and open any app. The VPN keeps running in the background.");
        } else {
            status.setText("Connecting…");
            status.setTextColor(Color.rgb(255, 210, 90));
            detail.setText("Finding a server");
            toggle.setText("Cancel");
            hint.setText("This can take up to a minute.");
        }
    }
}
