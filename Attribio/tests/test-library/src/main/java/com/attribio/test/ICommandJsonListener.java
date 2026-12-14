package com.attribio.test;


public interface ICommandJsonListener {
    void executeCommand(String className, String methodName, String jsonParameters);
}
