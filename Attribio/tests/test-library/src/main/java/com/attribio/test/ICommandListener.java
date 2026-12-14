package com.attribio.test;

import java.util.List;
import java.util.Map;


public interface ICommandListener {
    void executeCommand(String className, String methodName, Map<String, List<String>> parameters);
}
