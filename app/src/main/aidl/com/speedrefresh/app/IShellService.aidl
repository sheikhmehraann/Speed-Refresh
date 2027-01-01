package com.speedrefresh.app;

interface IShellService {
    boolean runCommand(String command);
    void destroy();
}
