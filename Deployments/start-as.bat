SETLOCAL
set AS_HOME=C:\TIBCOBE55\as\2.4
set PATH=%AS_HOME%\bin;%AS_HOME%\lib;%PATH%
set AS_SVR_1=%COMPUTERNAME%
set AS_DP_1_1=16001
set AS_DP_1_2=16002
set AS_DATA=C:\tmp1\DockOperations_data
set AS_LOGS=C:\tmp1\DockOperations_logs
set DISC_URL1=tcp://%AS_SVR_1%:%AS_DP_1_1%;%AS_SVR_1%:%AS_DP_1_2%
set MS=DockOperations

md %AS_DATA%
md %AS_LOGS%

start as-agent.exe -metaspace %MS% -member_name %MS%_1 -discovery %DISC_URL1% -listen tcp://%AS_SVR_1%:%AS_DP_1_1% -data_store %AS_DATA% -log %AS_LOGS%\%MS%_1.log -input DockOperations.msd -admin
start as-agent.exe -metaspace %MS% -member_name %MS%_2 -discovery %DISC_URL1% -listen tcp://%AS_SVR_1%:%AS_DP_1_2% -data_store %AS_DATA% -log %AS_LOGS%\%MS%_2.log