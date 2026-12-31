// 残卷的九张法术和七篇密文。每人按这里的次序各给一次，次序不要改；改内容用 /reload 生效。
// code 是 HexParse 代码（整段即一个列表），换行、缩进和 comment_ 原样保留；反引号字符串里的反斜杠要写两个。
let afRemnantSpells = [
    { id: 'celestial-globe', code: `comment_575点
(
  comment_倾角
  duplicate, num_25, modulo
  const/vec/nx, over, const/double/pi, mul, num_48, div
  moreiotas:matrix/rotation
  comment_方位
  rotate, const/vec/ny, swap, const/double/pi, mul, num_11.5, div
  moreiotas:matrix/rotation, mul
  comment_半径
  swap, num_0.8, mul, num_5, add, const/vec/px, mul
  mul, moreiotas:matrix/unmake
  get_caster, entity_pos/eye, add
)
num_574, homo:range_list, hexflow:pure_map, write/local
comment_每段6点
num_1, (
  homo:silence
  (read/local, swap, homo:uiua_drop, num_6, homo:uiua_take, hexal:particles)
  num_0, num_570, num_5, homo:sequence_list, hexflow:pure_map, mask_v
), homo:id_write
comment_连画两次
num_1, homo:id_read, eval
num_1, homo:id_read, num_60, homo:time` },
    { id: 'thoth-imitation', code: `comment_1初始栈
num_10
stack_len, last_n_list, num_1, swap, homo:id_write
comment_2剩余
num_2, num_5, homo:range_list, homo:id_write
comment_3运行
num_3, (add), homo:id_write
comment_4结果
num_4, empty_list, homo:id_write
comment_5起点
(), eval/cc, num_5, swap, homo:id_write
comment_还原
num_1, homo:id_read, splat
num_2, homo:id_read, deconstruct
num_2, rotate, homo:id_write
comment_运行_收集
num_3, homo:id_read, eval
stack_len, last_n_list
num_4, homo:id_read, swap, add
num_4, swap, homo:id_write
comment_跳回
num_2, homo:id_read, bool_coerce
(num_5, homo:id_read, duplicate, eval), (), if, eval
comment_返回
num_1, homo:id_read, splat
num_4, homo:id_read, print` },
    { id: 'self-reference', code: `(
  comment_复写
  duplicate, construct, runtime_escape, runtime_escape, construct, print, mask_v
  comment_下阕
  (bool_coerce, (), runtime_escape, halt, if, eval, swap, eval)
  comment_上阕
  (duplicate, construct, runtime_escape, runtime_escape, construct, swap, num_1, sub, duplicate)
  comment_合
  swap, add
  comment_起
  num_3, swap, duplicate, construct, runtime_escape, runtime_escape, construct, eval
)
duplicate, construct, runtime_escape, runtime_escape, construct, eval` },
    { id: 'meta-booth', code: `comment_1规则
num_1, (
  stack_len, last_n_list
  num_2, duplicate, homo:id_read, num_2, fisherman/copy, append, homo:id_write
  splat, num_1, add
), hexparse:remove_comments, homo:id_write
comment_4数据
num_4, num_1, num_2, num_3, num_3, last_n_list, homo:id_write
comment_6转文字
num_6, (
  moreiotas:string/iota, runtime_escape, ".00", moreiotas:string/split
  (add), swap, hexflow:pure_reduce, splat
  duplicate, abs, num_300, greater, (num_0, num_300, slice), (), if, eval
), homo:id_write
comment_3运行_显示
num_3, (
  comment_图案
  duplicate, moreiotas:string/empty, num_21, duplicate_n, num_21, last_n_list, add
  (duplicate, num_100, add, rotate_reverse, index, homo:prototype/canvas_write)
  num_20, homo:range_list, for_each, mask_vv
  num_2, empty_list, homo:id_write
  comment_初始栈
  num_10, swap, num_1, hexflow:call_stack
  stack_len, last_n_list, num_6, homo:id_read, eval, num_140, swap, homo:prototype/canvas_write
  comment_各轮
  num_6, homo:id_read, num_2, homo:id_read, hexflow:pure_map
  moreiotas:string/empty, num_3, duplicate_n, num_3, last_n_list, add
  (duplicate, num_130, add, rotate_reverse, index, homo:prototype/canvas_write)
  num_2, homo:range_list, for_each, mask_vv
), homo:id_write
comment_5添加按钮
num_5, (
  (mask_v, runtime_escape), swap, append, (num_3, homo:id_read, eval), add
  num_15, num_7
  homo:data_get, num_2, div, floor, num_891, mul
  homo:data_get, num_2, modulo, num_16, mul, num_1550, add, add
  construct_vec, rotate_reverse
  homo:data_get, rotate_reverse, homo:prototype/canvas_button
  homo:data_add
), homo:id_write
comment_区域_绘彩_不透明度
runtime_escape, vec_78_70_0
runtime_escape, [
  [vec_81_81_3362, 13, 64]
], hexparse:remove_comments
homo:prototype/canvas_open
comment_标题
runtime_escape, vec_27_7_667, num_200, runtime_escape, "元运行", homo:prototype/canvas_display
runtime_escape, vec_19_5_779, num_201, runtime_escape, "图案", homo:prototype/canvas_display
runtime_escape, vec_19_5_3857, num_202, runtime_escape, "每轮开始时的栈", homo:prototype/canvas_display
runtime_escape, vec_19_5_5639, num_203, runtime_escape, "最后的栈", homo:prototype/canvas_display
comment_100至120图案
(
  num_5, num_10, num_2, fisherman/copy, duplicate, num_7, modulo, num_5, mul
  swap, num_7, div, floor, num_810, mul, add, num_1501, add, construct_vec
  swap, num_100, add, moreiotas:string/empty, homo:prototype/canvas_display
)
num_20, homo:range_list, hexflow:pure_map, mask_v
comment_130至132各轮_140最后
(
  num_35, num_5, num_2, fisherman/copy, num_405, mul, num_4351, add, construct_vec
  swap, num_130, add, moreiotas:string/empty, homo:prototype/canvas_display
)
num_2, homo:range_list, hexflow:pure_map, mask_v
runtime_escape, vec_35_5_6133, num_140, moreiotas:string/empty, homo:prototype/canvas_display
comment_按钮
num_0, homo:data_set
runtime_escape, "赫尔墨斯", (num_1, homo:id_read, eval), num_5, homo:id_read, eval
runtime_escape, "汉诺", (num_20, num_1, homo:id_read, num_1, hexflow:call_stack), num_5, homo:id_read, eval
runtime_escape, "厄科", (num_1, homo:id_read, num_3, homo:echo), num_5, homo:id_read, eval
runtime_escape, "海奎特", (num_-3, num_1, homo:id_read, homo:while), num_5, homo:id_read, eval
runtime_escape, "托特", (num_1, homo:id_read, num_4, homo:id_read, for_each), num_5, homo:id_read, eval
runtime_escape, "玛特", (num_1, homo:id_read, num_4, homo:id_read, hexflow:pure_map), num_5, homo:id_read, eval
runtime_escape, "康威", (num_1, homo:id_read, num_4, homo:id_read, hexflow:pure_reduce), num_5, homo:id_read, eval
runtime_escape, "卡戎", (num_1, homo:id_read, runtime_escape, halt, append, num_4, homo:id_read, for_each), num_5, homo:id_read, eval
runtime_escape, "伊里斯", ((write/local), eval/cc, num_1, homo:id_read, eval, duplicate, num_13, less, (read/local, eval), (), if, eval), num_5, homo:id_read, eval
runtime_escape, "阿尔刻", (((write/local, read/local, eval, read/local, eval), caduceus:eval/control, num_1, homo:id_read, eval), caduceus:eval/prompt), num_5, homo:id_read, eval
runtime_escape, "普罗米修斯", ((num_1, homo:id_read, eval, duplicate, num_13, less, num_0, num_10, if, caduceus:eval/goto, mask_-), caduceus:eval/setup_goto), num_5, homo:id_read, eval
runtime_escape, "杰格拉格", (num_1, homo:id_read, num_4, homo:id_read, reverse, hexflow:sort_by/key), num_5, homo:id_read, eval` },
    { id: 'tesseract', code: `homo:silence
comment_1顶点
num_1, num_-1, num_1, num_2, last_n_list
duplicate, div, duplicate, div
(splat, add), swap, hexflow:pure_map
moreiotas:matrix/make, homo:id_write
comment_中心
get_caster, entity_pos/eye, get_caster, get_entity_look, num_8, mul, add, write/local
(
  homo:silence
  comment_旋转
  num_4, moreiotas:matrix/identity, hexal:current_tick, num_0.03, mul, cos, mul
  runtime_escape, [[0, 0, 0, 1], [0, 0, 1, 0], [0, -1, 0, 0], [-1, 0, 0, 0]]
  moreiotas:matrix/make, hexal:current_tick, num_0.03, mul, sin, mul, add
  num_4, moreiotas:matrix/identity, hexal:current_tick, num_0.02, mul, cos, mul
  runtime_escape, [[0, 1, 0, 0], [-1, 0, 0, 0], [0, 0, 0, 1], [0, 0, -1, 0]]
  moreiotas:matrix/make, hexal:current_tick, num_0.02, mul, sin, mul, add, mul
  num_1, homo:id_read, mul
  comment_投影
  moreiotas:matrix/unmake/direct
  (
    splat, add, num_5, swap, sub, num_80, swap, div
    rotate_reverse, num_0, construct_vec, mul
  )
  swap, hexflow:pure_map
  comment_32棱
  runtime_escape, [0, 1, 5, 4, 6, 7, 5, 13, 12, 14, 15, 13, 9, 8, 10, 11, 9, 1, 3, 7, 15, 11, 3, 2, 6, 14, 10, 2, 0, 4, 12, 8, 0]
  homo:all_index_of
  read/local, swap, num_1, homo:eye_shape
)
comment_10秒
num_200, homo:forever
comment_颜色_时长_大小_编号
runtime_escape, vec_24_48_64, num_11, num_1, num_1, homo:eye_style` },
    { id: 'tear', code: `comment_目标
get_caster, entity_pos/eye, get_caster, get_entity_look, raycast/entity, write/local
comment_初速
read/local, get_caster, get_entity_look, num_0.9, mul, homo:tear
comment_反转_加速0.9
(
  read/local, duplicate, get_entity_velocity
  duplicate, duplicate, abs, div, num_0.9, mul
  over, add, add, num_-1, mul, homo:tear
)
comment_次数
read/local, hexal:health, num_0.5, pow, num_0.9, div, ceil
homo:echo` },
    { id: 'light-orb', code: `comment_朝向_前上右三列
get_caster, get_entity_look, get_caster, homo:head, div
duplicate, const/vec/py, swap, div
swap, const/vec/py, swap
num_3, last_n_list, moreiotas:matrix/make, write/local
comment_光球_在脚上三格
get_caster, entity_pos/foot, \\, vec_0_3.02_0, add
comment_放光
duplicate, duplicate, \\, vec_-2.7189_1.2679_0, read/local, swap, mul, moreiotas:matrix/unmake, add, num_10, homo:light_source
comment_棱镜
duplicate, \\, vec_-2.7189_1.2679_0, read/local, swap, mul, moreiotas:matrix/unmake, add, over, \\, vec_2.6239_1.4544_0, read/local, swap, mul, moreiotas:matrix/unmake, add, homo:light_prism
comment_首段_两镜一移色
num_3, fisherman/copy, \\, vec_-2.9886_-0.2615_0, read/local, swap, mul, moreiotas:matrix/unmake, add, homo:light_mirror, num_2, fisherman/copy, \\, vec_-2.9886_-0.2615_0, read/local, swap, mul, moreiotas:matrix/unmake, add, homo:light_mirror, over, \\, vec_-2.9886_-0.2615_0, read/local, swap, mul, moreiotas:matrix/unmake, add, num_1, homo:light_shift
comment_第一面分光
duplicate, \\, vec_-2.9886_-0.2615_0, read/local, swap, mul, moreiotas:matrix/unmake, add, over, \\, vec_2.4178_0.2116_1.7634, read/local, swap, mul, moreiotas:matrix/unmake, add, homo:light_disperse, num_2, fisherman/copy, \\, vec_-2.4575_-1.7207_0, read/local, swap, mul, moreiotas:matrix/unmake, add, homo:light_mirror, over, \\, vec_-2.4575_-1.7207_0, read/local, swap, mul, moreiotas:matrix/unmake, add, homo:light_mirror, duplicate, \\, vec_-2.4575_-1.7207_0, read/local, swap, mul, moreiotas:matrix/unmake, add, over, \\, vec_1.5_2.5981_0, read/local, swap, mul, moreiotas:matrix/unmake, add, num_1, homo:light_shift
comment_第二面分光
duplicate, \\, vec_1.5_2.5981_0, read/local, swap, mul, moreiotas:matrix/unmake, add, over, \\, vec_-1.2135_-2.1019_-1.7634, read/local, swap, mul, moreiotas:matrix/unmake, add, homo:light_disperse, num_2, fisherman/copy, \\, vec_0_3_0, read/local, swap, mul, moreiotas:matrix/unmake, add, homo:light_mirror, over, \\, vec_0_3_0, read/local, swap, mul, moreiotas:matrix/unmake, add, homo:light_mirror, duplicate, \\, vec_0_3_0, read/local, swap, mul, moreiotas:matrix/unmake, add, over, \\, vec_-1.0261_-2.8191_0, read/local, swap, mul, moreiotas:matrix/unmake, add, num_1, homo:light_shift
comment_第三面分光_两面移色
duplicate, \\, vec_-1.0261_-2.8191_0, read/local, swap, mul, moreiotas:matrix/unmake, add, over, \\, vec_0.8301_2.2807_1.7634, read/local, swap, mul, moreiotas:matrix/unmake, add, homo:light_disperse, num_2, fisherman/copy, \\, vec_3_0_0, read/local, swap, mul, moreiotas:matrix/unmake, add, num_-1, homo:light_shift, over, \\, vec_3_0_0, read/local, swap, mul, moreiotas:matrix/unmake, add, num_-1, homo:light_shift
comment_天枢相辅_射向准星
duplicate, \\, vec_3_0_0, read/local, swap, mul, moreiotas:matrix/unmake, add, get_caster, entity_pos/eye, get_caster, get_entity_look, num_60, mul, add, \\, false, homo:light_mirror, mask_v` },
    { id: 'fugue', code: `comment_BWV578_降小三度
homo:silence
comment_8声部
num_8, (
  (
    comment_时刻
    moreiotas:string/space, moreiotas:string/split
    duplicate, num_0, index, moreiotas:string/parse, num_1, sub, num_64, mul
    num_2, fisherman/copy, num_0, index, eval, add, rotate_reverse
    comment_拼接
    (runtime_escape), swap, append, add, num_9, homo:id_read, add
    swap, homo:time
  )
  swap, for_each, mask_vv
), homo:id_write
comment_9排定
comment_错开_角度_乐器_音域_谱子
num_9, (
  homo:silence
  comment_清空
  num_8, const/null, homo:id_write
  num_9, const/null, homo:id_write
  comment_小节_延续音_基准音_各行
  comment_1当前音_2位置_3开始_4基准音_5时值
  duplicate, num_3, homo:uiua_drop, swap, num_3, homo:uiua_take
  (moreiotas:string/parse), swap, hexflow:pure_map, splat
  num_4, swap, homo:id_write
  num_1, swap, homo:id_write
  num_1, sub, num_32, mul, duplicate, homo:data_set, num_3, swap, homo:id_write
  comment_时值
  num_5, num_2, homo:id_write
  (
    comment_y休止_z延续
    num_5, homo:id_read, swap, homo:str_to_num
    (
      duplicate, num_25, equals
      (num_2, const/null, homo:id_write)
      (
        duplicate, num_25, less
        (duplicate, num_4, homo:id_read, add, num_1, sub, num_1, swap, homo:id_write), (), if, eval
        comment_位置
        num_4, fisherman/copy, homo:data_get, num_16, div, add, const/double/pi, mul
        duplicate, cos, num_5, mul
        homo:data_get, num_32, modulo, num_0.14, mul
        num_1, homo:id_read, num_6, fisherman/copy, sub, num_0.04, mul, add
        rotate, sin, num_5, mul, construct_vec
        comment_上一位置
        homo:data_get, num_32, modulo, bool_coerce, num_2, homo:id_read, bool_coerce, and
        (num_2, homo:id_read), (duplicate), if, eval
        over, num_2, swap, homo:id_write, swap
        comment_新音_延续
        num_2, fisherman/copy, num_25, less
        (
          comment_乐器
          num_1, homo:id_read, num_5, fisherman/copy, sub
          duplicate, num_24, greater, abs, over, num_0, less, abs, sub, num_1, add
          num_7, fisherman/copy, over, index
          rotate_reverse, num_1, sub, num_12, mul, sub, num_4, last_n_list
          (
            homo:silence, splat
            get_caster, entity_pos/foot, write/local
            num_2, fisherman/copy, read/local, add, rotate_reverse, beep
            read/local, add, swap, read/local, add, num_2, last_n_list, hexal:particles
          )
        )
        (
          num_2, last_n_list
          (
            homo:silence, splat
            get_caster, entity_pos/foot, write/local
            read/local, add, swap, read/local, add, num_2, last_n_list, hexal:particles
          )
        )
        if, eval
        comment_排定
        (runtime_escape), rotate, append, swap, add
        homo:data_get, num_3, homo:id_read, sub, num_2, mul, num_60, add
        num_7, fisherman/copy, sub, homo:time
      )
      if, eval
      over, homo:data_get, add, homo:data_set
      stack_len, last_n_list, mask_v
    )
    swap, for_each
    num_5, num_3, num_5, homo:id_read, sub, homo:id_write
    stack_len, last_n_list, mask_v
  )
  swap, for_each
), homo:id_write
comment_第一声部
(num_1, num_0, num_7, num_0, num_5, num_3, last_n_list, num_54)
runtime_escape, [
  "1 0 59 fzzzmzzzizzzzzhzfzizhzfzezhzazzz"
  "3 59 59 fzazhzazizhfhzazfzafhzahizhfhamk"
  "5 69 59 ihfihfehfafhikmopompomlomzhzmzoz"
  "7 73 70 egeg igigigeg igijigedeigiaigibigiaigi"
  "9 78 62 mjijojijqjijojijezmzczlzazezjzmz"
  "11 74 66 gzmzzzgzfzkzzzfzdbdfdmkmbkjkajhj"
  "13 75 63 nzzzzzzzyyyyyyyyyyyyyyyyeigiaigi"
  "15 71 63 bigiaigiezzzgzzzizzzgzzzzzezzzdz"
  "17 66 59 zzazfhifhzmzlzoztutrpomlmzzzuzzz"
  "19 79 73 azzzzzfz gfgfgfgfgfgfgfgf zzzzzzzzzzzzzzzz"
  "21 78 71 zzzzzzzzzfhihfdcdzzzzzzzzzazfzdz"
  "23 74 66 gzzzzzzzzzdzizgzfzzzzkjkdzzzzbad"
  "25 69 59 ihfihfehfacefafhifikmhmkizzzzzhz"
  "27 66 59 fzizhzfzezhzazzzfzazhzazizhfhzaz"
  "29 59 59 fzafhzahizhfhamkihfihfehfikmnihf"
  "31 64 59 ehikmhfdbfhikfdbadfhimkihkmnprpn"
  "33 72 62 jmkjhfehfacefhfhjljl mlmlmljl mkmomkjh"
  "35 69 66 figiaigibigiaigifbabgbabibabgbab"
  "37 67 64 dfhdihfihfhihfdhfdfhfdcfdcdfdcad"
  "39 67 60 gzozzzfzezmzzzezczlzzzczaejhgeca"
  "41 60 59 abdfhikhidfhikikmomo popopomo poprpzpz"
  "43 74 74  cacacacacacacacacacacacacacacaca zzzzzzzzzzzzzzzz"
  "45 74 67 zfhjczzlmlmomljhfefhfecaljlmljhf"
  "47 72 66 fdfgfdbakiklkigfdcdfdfgdizzzzlki"
  "49 74 64 izzzzzzzzfhikmnkefheazzzfzzzmzzz"
  "51 76 64 izzzzzhzfzizhzfzezhzazzzfzazhzaz"
  "53 64 64 izhfhzazfzafhzahizhfhamkihfihfeh"
  "55 71 55 ovrvorjmlolohlcfetqtmqhljmjmfjae"
  "57 59 54 dspsmphkjmjmfjadbzkzazjzkzzzzzzz"
  "59 64 59 fihfmhakimkipkdnmpnmrmfporpotohr"
  "61 76 75 azzzbzdzezzzzzzzzzzzdzzzzzzzbzzz"
  "63 76 71 zzzzezzzfzzzzzzzzzazfzhzihfhefef"
  "65 76 63 pnmkigedeigiaigibigiaigiebabgbab"
  "67 64 63 ibabgbabeznzdzmznzzz"
], hexparse:remove_comments, num_8, homo:id_read, eval
comment_第二声部
(num_9, num_0.5, num_7, num_0, num_5, num_3, last_n_list, num_54)
runtime_escape, [
  "6 0 59 azzzhzzzdzzzzzcz"
  "7 61 54 fzizhzfzezhzazzzfzazhzazizhfhzaz"
  "9 54 54 fzafhzahizhfhamkihfihfehfafhikmo"
  "11 68 59 kikmkihkihikihfihzfzezazfzzzzzzz"
  "13 64 57 zzczhzjzkmkm omomomkm omopomkjczzzazzz"
  "15 57 57 czzzazzzzhghzhghzhghzhghczzzazzz"
  "17 57 55 azzzyyyyyyyyyyyyyyyyyyyyyyyyyyyy"
  "21 55 66 yyyyyyyyyyyyyyyyyyazfzdzbzzzzzzz"
  "23 67 63 zzbzgzezdzzzzzzzzzzzbzzzzzzzazzz"
  "25 63 64 azyyyyyyyyyyyyyyyyyyyyyyyyyyyyyy"
  "33 64 54 bzzzizzzfzzzzzdzbzfzdzbzazdzzziz"
  "35 62 62 azzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz"
  "45 62 57 yyyyyyyyyyfzkzjzhzzzzzzzzzazjzhz"
  "47 64 55 hzzzzzzzzzazjzhzfzzzzzzzzfecbzzz"
  "49 56 56 bzzzzzzzzzbzjzgzzzzzzgededbedbad"
  "51 59 52 fafhikikmifmnkmnhihfezhzazzzzzzz"
  "53 52 59 zzzzzzzzzzzzzzzzzzzzzzzzzzfzdbad"
  "55 62 48 mzzzzzzzzzjzgzczhzzzzzzzzzhzezaz"
  "57 48 47 hzzzzzzzzzhzezazfzzzzzzzfihfmhak"
  "59 57 54 bzfzazfzzzkzdzizzzizfzkzzzkzhzmz"
  "61 66 64 zihfdhchanmkmkihizzzzzzzhzzzzzzz"
  "63 71 64 fzzzzzzzdhfdcdacdfdfhihfdzhzfzdz"
  "65 67 59 hzzzzzaz babababababababa zzzzzzzzzzzzzzzz"
  "67 59 59 zzzzzzzzzzbzzzazazzz"
], hexparse:remove_comments, num_8, homo:id_read, eval
comment_第三声部
(num_17, num_1, num_4, num_7, num_0, num_3, last_n_list, num_42)
runtime_escape, [
  "12.5 0 52 azzzhzzz"
  "13 59 47 izzzzzhzfzizhzfzezhzazzzfzazhzaz"
  "15 47 47 izhfhzazfzafhzahizhfhamkihfihfeh"
  "17 54 47 fafhikmopompomlomzhzmzozprpr trtrtrpr"
  "19 64 58 igijigedeigiaigibigiaigiebabgbab"
  "21 59 47 tmlmrmlmpzom mlmlmlmz mkmomkihfdfhfdba"
  "23 47 43 omoqomljhfhjhfecamoqrzzzzlmoqzzz"
  "25 59 47 fzzzmzzzizzzzzhzfihfefcefacefafh"
  "27 54 51 egeg igigigeg igijigedeigiaigibigiaigi"
  "29 59 51 ebabgbabibabgbabbzezgedgezzzzige"
  "31 55 45 jzzzzmkjhzzzzkjhfzzzzzezfzdzczaz"
  "33 45 43 azzzzzzzzzozmzlzjzzzzzzzhzzzhzzz"
  "35 50 50 fzazhzazjzhfhzazfzafhzahjzhfhamk"
  "37 60 50 jhfjhfehfzozzzczezmzzzazczmzhzlz"
  "39 61 54 igikigfigfgigfdgfdfgfdbfdbdfdbad"
  "41 57 55 aceacefcecacefefhjhj ljljljhj ljlmljhf"
  "43 60 54 figiaigibigiaigifnmngnmninmngnmn"
  "45 67 52 ptrpomkihzzzzzzzzzazfzdzczzzzzzz"
  "47 54 48 zzczhzgzezzzzzzzzzazfzezczzzezzz"
  "49 52 52 zacefhifbzzzzzzzazczezzzfzyyyyyy"
  "55 57 43 yyjzfzczhzzzzzzzzzhzezazfzzzzzzz"
  "57 48 35 zznzkzhzmzzzzzzzfihfmhakizmzezmz"
  "59 47 51 bzzzazzzbzzzdzzzezzzfzzzgzzzhzzz"
  "61 58 55 ezzzgzizjzzzlzmzojhfolhlahfemjfj"
  "63 64 52 cihfolhladhmlmjlmzzzzzlzmzzzozhz"
  "65 59 51 izzzzzazbzzzgzzzezzzgzzzezzzdzzz"
  "67 54 52 azzzczzzazdzfzczezzz"
], hexparse:remove_comments, num_8, homo:id_read, eval
comment_第四声部
(num_25, num_1.5, num_4, num_4, num_7, num_3, last_n_list, num_30)
runtime_escape, [
  "17.5 0 47 azzzhzzzdzzzzzczazdzczaz"
  "19 47 42 ezhzazzzfzazhzazizhfhzazfzafhzah"
  "21 49 35 pzomozhzmzfzhzzzazzzyyyyyyyyyyyy"
  "25 35 40 yyyyyyyyyyyyyyyyyyyyyyyyyyazmzkz"
  "27 50 35 nzzzbzzzazmz nmnmnmnm zzzzzzzzzzzzzzzz"
  "29 47 45 zzzzzzzzzzzzzzzzzzzzzzzzzzzzazzz"
  "31 45 38 zzzzfzzzzzzzezzzfzezczzzazzzyyyy"
  "41 38 38 fzzzmzzzjzzzzzhzfzjzhzfzezhzazzz"
  "43 38 38 fzazhzazjzhfhzazfzafhzahjzhfhzaz"
  "45 38 38 jzkzmzazfzzzzzzzhzzzzzzzazzzzzzz"
  "47 38 35 izzzzzzzbzzzzzzzgzzzzzzzazzzfzzz"
  "49 40 33 azzzzzzzfzzzzzzzhzzzzzzzzzzzzzzz"
  "51 40 33 azhzmzozpzzzrzzztzzzztrtptrtltrt"
  "53 52 44 bigiaigienmngnmninmnimkmbzezgziz"
  "55 52 45 azzzyyyyyyyyyyyyyyyyyyyyyyyyyyyy"
  "63 45 52 yyyyyyyyazzzhzzzdzzzzzczazdzczaz"
  "65 52 47 ezhzazzzfzazhzazizhfhzazfzafhzah"
  "67 54 40 pzomozhzmzizfzhzazzz"
], hexparse:remove_comments, num_8, homo:id_read, eval` },
    { id: 'death', code: `comment_目标
get_caster, entity_pos/eye, get_caster, get_entity_look, raycast/entity, write/local
comment_2约分
num_2, (
  num_3, rotate, homo:id_write
  (
    comment_最大公因数
    duplicate, num_3, homo:id_read, swap, (tuck, modulo), homo:while, mask_v
    num_3, num_3, homo:id_read, num_2, fisherman/copy, div, homo:id_write
    num_0, rotate_reverse, construct_vec
  )
  swap, hexflow:pure_map
), homo:id_write
comment_10试第i种
num_10, (
  comment_8向量数
  num_8, over, num_6, modulo, num_3, div, floor, num_9, add, homo:id_write
  comment_血量减0至4
  duplicate, num_6, div, floor
  num_1, homo:id_read, num_0, num_1, homo:id_read, num_0, index, num_3, fisherman, sub, replace
  comment_5以零约尽_6与7互约
  over, num_3, modulo, num_3, swap, sub, homo:uiua_rotate, splat
  num_7, swap, homo:id_write, num_6, swap, homo:id_write, num_5, swap, homo:id_write
  num_6, homo:id_read
  num_7, homo:id_read, duplicate, num_5, homo:id_read, num_8, homo:id_read, num_4, last_n_list
  num_2, homo:id_read, eval
  runtime_escape, [0, 1, 2, 3, 5, 7, 11, 13], num_3, homo:id_read, index_of, num_0, greater_eq
  num_7, homo:id_read
  num_6, homo:id_read, duplicate, num_5, homo:id_read, num_8, homo:id_read, num_4, last_n_list
  num_2, homo:id_read, eval
  runtime_escape, [0, 1, 2, 3, 5, 7, 11, 13], num_3, homo:id_read, index_of, num_0, greater_eq
  rotate, and
  num_0, num_0, num_5, homo:id_read, construct_vec, singleton
  num_8, homo:id_read, num_10, equals
  (num_6, homo:id_read, num_7, homo:id_read, num_1, construct_vec, append), (), if, eval
  comment_还原次序
  num_4, runtime_escape, [3, 0, 1, 2], hexflow:mass_rotate
  num_-3, fisherman, num_3, last_n_list
  rotate, num_3, modulo, num_3, add, homo:uiua_rotate
  num_4, swap, homo:id_write
), homo:id_write
comment_11尝试
num_11, (
  comment_1血量_距离_秒数
  num_1
  read/local, hexal:health, ceil
  read/local, entity_pos/foot, num_16, modulo, num_16, add, num_16, modulo, abs, ceil
  read/local, homo:entity_age, num_20, div, ceil
  num_3, last_n_list, homo:id_write
  comment_首个可行
  (duplicate, num_10, homo:id_read, eval, runtime_escape, halt, (mask_v), if, eval)
  num_29, homo:range_list, hexflow:pure_map
  duplicate, bool_coerce
  (
    splat, num_9, swap, homo:id_write
    comment_傀影
    num_9, homo:id_read, num_6, div, floor, duplicate, bool_coerce
    (
      read/local, read/local, homo:entity_name, rotate, homo:probe, homo:simulation
      bool_coerce, (mask_vvv), (), if, eval
    )
    (mask_v), if, eval
    comment_重算
    num_1, num_1, homo:id_read, num_0, read/local, hexal:health, ceil, replace, homo:id_write
    num_9, homo:id_read, num_6, modulo, num_10, homo:id_read, eval
    (
      homo:otherworld, num_4, homo:id_read, splat, read/local
      homo:stack/all_size, num_-1, mul, num_2, sub, homo:range_list, num_-4, fisherman
      homo:depth, homo:avada_kedavra
      mask_vv, num_100, homo:data_set
    )
    (), if, eval
  )
  (mask_v), if, eval
  comment_1秒后重试_至多10次
  homo:data_add, homo:data_get, num_10, less
  (num_11, homo:id_read, num_20, homo:time), (), if, eval
), homo:id_write
num_0, homo:data_set, num_11, homo:id_read, eval` },
]

// AES 密文，原样写入为字符串
let afRemnantCiphers = [
    'U2FsdGVkX194Fzl1x23DDLjaYMhU1efe+pJK3qBL6a4=',
    'U2FsdGVkX19gfMuzzFzFJOzSBNyeKZEr+DwcSwPTIZRuA069I1LG7GMHteauSyTF',
    'U2FsdGVkX18Cefgoza8F1xIRvfM7ywvE201xO8gbPmPrVfccXA2sbMGBEefCbcFBLjPUQfgK4Mr7cvwIuT7/Ew==',
    'U2FsdGVkX181pzBGEdx9P1mL+DeujzCOlxt1ZuORcDoxfdJbbsK+W1EtqZIkleBR4864ybf5SvhwIu+pDfg6RQ==',
    'U2FsdGVkX19+tYiKNEEwlfa8ZFysoUnDiLwcfDOO+lXjtKXiIlxI//faXANufuPE/9SDMNBZ5otgYkFrnZ77XGuRX22ZG1R4jVOwlFvkw2VjdUvcP9C6zdbfbkvCmr+/',
    'U2FsdGVkX19j6LD4pNuk2f3vy5q+m4OgODtkOG5uzThdKI/qQOCOfU63JvmMEhSk89eo2/z9AJlrrgr2Rin5ABoqDKnVDEb2RKUcG5AM0ro=',
    'U2FsdGVkX19rPCAAAT1a5n2ekZzpLmZbVBaaygVrbMnlKtCaMcXVoyU5sGOc5cB/mPpaDUXq3lXyOsaMsMuGkc/Iei1UFEvGiQIpAh4HGXa+J2xl4ewzvK3C8d62WYicup5rVKl0AbKLlBIktJyTf3gQonjXolgPqzrxMB4rZ5ZeSWFYSusWV9Fu+d7f831F',
]
