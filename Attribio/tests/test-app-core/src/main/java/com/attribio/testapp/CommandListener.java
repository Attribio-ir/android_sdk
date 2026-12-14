package com.attribio.testapp;

import android.content.Context;
import android.util.Log;

import com.attribio.test.ICommandListener;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;


public class CommandListener implements ICommandListener {
    AttribioCommandExecutor attribioCommandExecutor;

    public CommandListener(Context context) {
        attribioCommandExecutor = new AttribioCommandExecutor(context);
    }

    @Override
    public void executeCommand(String className, String methodName, Map<String, List<String>> parameters) {
        switch (className) {
            case "Attribio":
                attribioCommandExecutor.executeCommand(new Command(className, methodName, parameters));
                break;
            default:
                debug("Could not find %s class to execute", className);
                break;
        }
    }

    static void debug(String message, Object... parameters) {
        try {
            Log.d("TestApp", String.format(Locale.US, message, parameters));
        } catch (Exception e) {
            Log.e("TestApp", String.format(Locale.US, "Error formating log message: %s, with params: %s"
                    , message, Arrays.toString(parameters)));
        }
    }
}
