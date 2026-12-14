package com.attribio.examples;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;

import com.attribio.sdk.Attribio;
import com.attribio.sdk.AttribioDeeplink;
import com.attribio.sdk.OnIsEnabledListener;

public class MainActivity extends AppCompatActivity {
    private static final String EVENT_TOKEN_SIMPLE = "g3mfiw";

    private Button btnEnableDisableSDK;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Intent intent = getIntent();
        Uri data = intent.getData();
        AttribioDeeplink attribioDeeplink = new AttribioDeeplink(data);
        Attribio.processDeeplink(attribioDeeplink, getApplicationContext());

        // Attribio UI according to SDK state.
        btnEnableDisableSDK = (Button) findViewById(R.id.btnEnableDisableSDK);
    }

    @Override
    public void onResume() {
        super.onResume();

        Attribio.isEnabled(this, new OnIsEnabledListener() {
            @Override
            public void onIsEnabledRead(boolean isEnabled) {
                if (isEnabled) {
                    btnEnableDisableSDK.setText(R.string.txt_disable_sdk);
                } else {
                    btnEnableDisableSDK.setText(R.string.txt_enable_sdk);
                }
            }
        });

    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        int id = item.getItemId();

        if (id == R.id.action_settings) {
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    public void onTrackSimpleEventClick(View v) {
        Attribio.trackCustomEvent(EVENT_TOKEN_SIMPLE);
    }

    public void onEnableDisableOfflineModeClick(View v) {
        if (((Button) v).getText().equals(
                getApplicationContext().getResources().getString(R.string.txt_enable_offline_mode))) {
            Attribio.switchToOfflineMode();
            ((Button) v).setText(R.string.txt_disable_offline_mode);
        } else {
            Attribio.switchBackToOnlineMode();
            ((Button) v).setText(R.string.txt_enable_offline_mode);
        }
    }

    public void onEnableDisableSDKClick(View v) {
        Attribio.isEnabled(this, new OnIsEnabledListener() {
            @Override
            public void onIsEnabledRead(boolean isEnabled) {
                if (isEnabled) {
                    Attribio.disable();
                    ((Button) v).setText(R.string.txt_enable_sdk);
                } else {
                    Attribio.enable();
                    ((Button) v).setText(R.string.txt_disable_sdk);
                }
            }
        });

    }

    public void onIsSDKEnabledClick(View v) {

        Attribio.isEnabled(this, new OnIsEnabledListener() {
            @Override
            public void onIsEnabledRead(boolean isEnabled) {
                if (isEnabled) {
                    Toast.makeText(getApplicationContext(), R.string.txt_sdk_is_enabled,
                            Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(getApplicationContext(), R.string.txt_sdk_is_disabled,
                            Toast.LENGTH_SHORT).show();
                }
            }
        });


    }

    public void onFireIntentClick(View v) {
        Intent intent = new Intent("com.android.vending.INSTALL_REFERRER");
        intent.setPackage("com.attribio.examples");
        intent.putExtra("referrer", "utm_source=test&utm_medium=test&utm_term=test&utm_content=test&utm_campaign=test");
        sendBroadcast(intent);
    }

    public void onServiceActivityClick(View v) {
        Intent intent = new Intent(this, ServiceActivity.class);
        startActivity(intent);
    }
}
