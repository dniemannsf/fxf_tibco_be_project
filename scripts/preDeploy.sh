#!/bin/bash
set -xe -o pipefail

Aliases=`/usr/local/bin/cloudops info|grep Aliases|awk '{print $2}'`
declare -A tibcoBEAliasMap=(["{{Hostname}}"]="$Aliases")

echo "TibcoBEAliasName=${tibcoBEAliasMap['{{Hostname}}']}" >> deploy_replace_tokens.properties

echo "$Aliases"
AS="aseai7299"
EnvName="{{environment.name}}"

if [[ "$Aliases" == *${AS}* ]]; then
   echo "You are under AS Server" 
   echo "You are under" $Aliases
   dos2unix {{environment.name}}/AS/DockOperations.msd
   sudo -u eai7299cm cp {{environment.name}}/AS/DockOperations.msd {{Wrk_Dir}}/
   sudo -u eai7299cm chmod 777 {{Wrk_Dir}}/DockOperations.msd
else
   mv DockOperations*.ear DockOperations.ear
   dos2unix {{environment.name}}/BE/{{HOSTNAME}}/globalVarOverride.cfg
fi