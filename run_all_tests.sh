#!/usr/bin/env bash

sbt clean scalafmtAll compile coverage test IntegrationTest/test coverageOff coverageReport