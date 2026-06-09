#!/bin/bash
set -xe -o pipefail

Alias="{{TibcoBEAliasName}}"
echo "$Alias"
AS="aseai7299"
EnvName="{{environment.name}}"

#Stop BE Servers
if [[ "$Alias" != *${AS}* ]]; then
   echo "You are in a BE Server and stopping agents"
   /opt/fedex/eai7299/scripts/stop_be_agents.sh
   sleep 5
else
   echo "You are a AS Servers"
fi

#Stop AS Servers

if [[ "$Alias" == *${AS}* ]]; then
   echo "You are in an AS Server stopping agents"
   sleep 5
   cd /opt/fedex/eai7299/scripts/
   ./stop_as_agents.sh
else
   echo "You are a BE Server, moving ear, cdd, log4j, cfg files."
   #only to BE Servers:
   cp ../DockOperations.ear {{DestDirectory}}/
   cp ../{{environment.name}}/BE/DockOperations.cdd {{DestDirectory}}/
   cp ../{{environment.name}}/BE/{{Hostname}}/log4j.xml {{DestDirectory}}/lib/
   cp ../{{environment.name}}/BE/{{Hostname}}/globalVarOverride.cfg {{DestDirectory}}/
fi

#Start Agents:

if [[ "$Alias" == *${AS}* ]]; then
   echo "You are in an AS Server starting agents."
   echo "You are about to start L4"
   cd /opt/fedex/eai7299/scripts
   ./start_as_agents.sh &
   wait
else
  echo "You are about to Start BE agents."
  if [[ "$Alias" == *beeai7299-01* ]]; then
     echo "You are under BE 01 Server"
     sleep 60
     #nohup {{Wrk_Dir}}/start_be_agents.sh > /dev/null 2>&1 &
     cd {{Wrk_Dir}}
     ./start_be_agents.sh &
     sleep 5
  elif [[ "$Alias" == *beeai7299-02* ]]; then
     echo "You are under BE 02 Server"
     sleep 60
     #nohup {{Wrk_Dir}}/start_be_agents.sh > /dev/null 2>&1 &
     cd {{Wrk_Dir}}
     ./start_be_agents.sh &
     sleep 5
  elif [[ "$Alias" == *beeai7299-03* ]]; then
     echo "You are under BE 02 Server"
     sleep 60
     nohup {{Wrk_Dir}}/start_be_agents.sh > /dev/null 2>&1 &
     sleep 5
  elif [[ "$Alias" == *beeai7299-04* ]]; then
     echo "You are under BE 02 Server"
     sleep 60
     nohup {{Wrk_Dir}}/start_be_agents.sh > /dev/null 2>&1 &
     sleep 5
  elif [[ "$Alias" == *beeai7299-05* ]]; then
     echo "You are under BE 02 Server"
     sleep 60
     nohup {{Wrk_Dir}}/start_be_agents.sh > /dev/null 2>&1 &
     sleep 5    
  elif [[ "$Alias" == *beeai7299-06* ]]; then
     echo "You are under BE 02 Server"
     sleep 60
     nohup {{Wrk_Dir}}/start_be_agents.sh > /dev/null 2>&1 &
     sleep 5    
  elif [[ "$Alias" == *beeai7299-07* ]]; then
     echo "You are under BE 02 Server"
     sleep 60
     nohup {{Wrk_Dir}}/start_be_agents.sh > /dev/null 2>&1 &
     sleep 5         
  fi
fi