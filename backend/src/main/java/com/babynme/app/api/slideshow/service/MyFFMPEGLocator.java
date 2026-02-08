package com.babynme.app.api.slideshow.service;

import ws.schild.jave.process.ffmpeg.DefaultFFMPEGLocator;

public class MyFFMPEGLocator extends DefaultFFMPEGLocator {
    @Override
    public String getExecutablePath() {
        // 'which ffmpeg' 명령어로 확인된 경로를 넣으세요. 보통 /usr/bin/ffmpeg 입니다.
        return "/usr/bin/ffmpeg";
    }
}
