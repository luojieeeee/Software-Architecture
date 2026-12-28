#!/usr/bin/env bash
# 将 11 张真实截图编译为带中文标题的演示视频（mp4）。
set -euo pipefail
cd "$(dirname "$0")"
FF=/e/ffmpeg/bin/ffmpeg
FONT="fonts/simhei.ttf"
SC=screenshots
OUT=video
CARDS=tmp_cards
mkdir -p "$OUT" "$CARDS"

FILTER_INTRO="drawtext=fontfile=$FONT:text='剪爱 Jian.Ai':fontcolor=white:fontsize=84:x=(w-text_w)/2:y=h/2-70,drawtext=fontfile=$FONT:text='连锁理发门店预约平台 · 功能演示':fontcolor=white:fontsize=40:x=(w-text_w)/2:y=h/2+30"
FILTER_OUTRO="drawtext=fontfile=$FONT:text='演示结束 · 感谢观看':fontcolor=white:fontsize=72:x=(w-text_w)/2:y=h/2-30,drawtext=fontfile=$FONT:text='剪爱 Jian.Ai · 后端7模块 + 支付/评价子域 + J1-J6 定时任务':fontcolor=white:fontsize=28:x=(w-text_w)/2:y=h/2+50"

# 片头 / 片尾（单帧 PNG）
"$FF" -y -f lavfi -i "color=c=0x1a365d:s=1440x900" -frames:v 1 -update 1 -vf "$FILTER_INTRO" "$CARDS/00_intro.png"
"$FF" -y -f lavfi -i "color=c=0x1a365d:s=1440x900" -frames:v 1 -update 1 -vf "$FILTER_OUTRO" "$CARDS/99_outro.png"

# 给每张截图叠加底部标题栏
i=1
declare -a SCENES=(
  "_customer_home.png|顾客端 · 门店与技师浏览"
  "_customer_book.png|顾客端 · 预约理发"
  "_customer_member.png|顾客端 · 我的会员（储值/积分）"
  "_customer_my.png|顾客端 · 我的预约"
  "_admin_dashboard.png|管理端 · 经营看板（KPI + 趋势）"
  "_admin_appointments.png|管理端 · 预约管理（确认/开始/完成）"
  "_admin_queue.png|管理端 · 排队叫号"
  "_admin_barbers.png|管理端 · 技师管理"
  "_admin_members.png|管理端 · 会员管理"
  "_admin_reviews.png|管理端 · 技师评价"
  "_admin_reports.png|管理端 · 经营报表"
)
for s in "${SCENES[@]}"; do
  f="${s%%|*}"; cap="${s##*|}"
  n=$(printf "%02d" "$i")
  F="drawtext=fontfile=$FONT:text='$cap':fontcolor=white:fontsize=40:x=40:y=h-78:box=1:boxcolor=0x1a365d@0.82:boxborderw=18"
  "$FF" -y -i "$SC/$f" -update 1 -vf "$F" "$CARDS/${n}_scene.png"
  i=$((i+1))
done

# 拼接清单（片头 4s，场景各 3.5s，片尾 3s）
LIST="demo_list.txt"
: > "$LIST"
echo "file '$CARDS/00_intro.png'" >> "$LIST"; echo "duration 4" >> "$LIST"
for c in "$CARDS"/[0-9][0-9]_scene.png; do
  echo "file '$c'" >> "$LIST"; echo "duration 3.5" >> "$LIST"
done
echo "file '$CARDS/99_outro.png'" >> "$LIST"; echo "duration 3" >> "$LIST"

"$FF" -y -f concat -safe 0 -i "$LIST" -r 25 -pix_fmt yuv420p -c:v libx264 -crf 23 "$OUT/demo.mp4"

echo "=== done ==="
ls -la "$OUT/demo.mp4"
