#!/bin/bash
cd "$(dirname "$(realpath "$0")")"
{
  # should run this script once every minute or so, as well as on boot

  BRANCH=release-prod
  JAVA_ARGS="-Xmx800m -Xms100m"

  exec {LOCK_RUN}>./_LOCKER__RUN_ || exit 0
  flock -n "$LOCK_RUN" || {
    echo "Server is still running..."
    exit 0
  }
  {
    if [ -f "./_STATUS__IS_RUNNING_" ]; then
      PID="$(cat ./_STATUS__IS_RUNNING_)"
      if [ "$(ps -p $PID -o comm=)" = "java" ]; then
        echo "Server is still running..."
        exit 0
      fi
      rm ./_STATUS__IS_RUNNING_
      sleep 10
    fi

    exec {LOCK_UPDATE}>./_LOCKER__UPDATE_ || exit 0
    flock -w 60 "$LOCK_UPDATE" || {
      echo "The update is already pulling..."
      exit 0
    }
    {
      git fetch origin "$BRANCH"
      if [ "$(git rev-parse HEAD)" = "$(git rev-parse origin/$BRANCH)" ]; then
        echo "Up-to-date!"

        sleep 5
        if [ -f "./_STATUS__IS_RUNNING_" ]; then
          PID="$(cat ./_STATUS__IS_RUNNING_)"
          if [ "$(ps -p $PID -o comm=)" = "java" ]; then
            echo "Server is still running..."
            exit 0
          fi
          rm ./_STATUS__IS_RUNNING_
          sleep 10
        fi
      else
        sleep 5
        if [ -f "./_STATUS__IS_RUNNING_" ]; then
          PID="$(cat ./_STATUS__IS_RUNNING_)"
          if [ "$(ps -p $PID -o comm=)" = "java" ]; then
            echo "Update is available, shutting down the server..."
            rm ./_ACTION__SHUTDOWN_
            exit 0
          fi
          rm ./_STATUS__IS_RUNNING_
          sleep 10
        fi

        echo "Update is available, pulling it..."
        git reset --hard "origin/$BRANCH"
        chmod -R 0777 .

        sleep 5
        if [ -f "./_STATUS__IS_RUNNING_" ]; then
          PID="$(cat ./_STATUS__IS_RUNNING_)"
          if [ "$(ps -p $PID -o comm=)" = "java" ]; then
            echo "Update is available, shutting down the server..."
            rm ./_ACTION__SHUTDOWN_
            exit 0
          fi
          rm ./_STATUS__IS_RUNNING_
          sleep 10
        fi

        echo "Running the updated run.sh..."
        flock -u "$LOCK_UPDATE"
        flock -u "$LOCK_RUN"
        bash ./run.sh
        exit
      fi
    }
    flock -u "$LOCK_UPDATE"

    echo "Starting the server..."
    java -server $JAVA_ARGS -jar ./server.jar 2>./_OUTPUT__ERRORS_ >./_OUTPUT__LOG_ &
  }
  flock -u "$LOCK_RUN"
} && exit 0
