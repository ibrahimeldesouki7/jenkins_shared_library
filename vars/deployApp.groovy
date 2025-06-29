#!/usr/bin/env groovy

import com.example.Docker
def call(String TAG) {
    return new Docker(this).deployApp(TAG)
}