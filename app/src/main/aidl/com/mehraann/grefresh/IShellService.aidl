package com.mehraann.grefresh;

interface IShellService {
    boolean runCommands(in String[] commands);
    void destroy();
}
