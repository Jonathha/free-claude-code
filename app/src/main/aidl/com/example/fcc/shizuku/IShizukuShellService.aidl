package com.example.fcc.shizuku;

interface IShizukuShellService {
    void destroy() = 16777114;
    int getUid() = 1;
    String exec(String command, String cwd, long timeoutMs) = 2;
}
