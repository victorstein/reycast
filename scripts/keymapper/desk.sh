d=$(dumpsys activity service SystemUIService WMShell dump 2>/dev/null)
ids=$(echo "$d" | sed -n 's/.*Desk ID= \([0-9]*\), Desk Display ID=0,.*Type=DESK.*/\1/p' | sort -n | uniq)
a=$(echo "$d" | sed -n 's/.*activeDesk=\([0-9]*\).*/\1/p' | head -1)
if [ "$DIR" = next ]; then t=$(echo "$ids" | awk -v a="$a" 'f{print;exit} $1==a{f=1}'); [ -n "$t" ] || t=$(echo "$ids" | head -1)
else t=$(echo "$ids" | awk -v a="$a" '$1==a{print p;exit}{p=$1}'); [ -n "$t" ] || t=$(echo "$ids" | tail -1); fi
