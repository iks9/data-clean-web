import fs from 'node:fs/promises'
import path from 'node:path'
import { SpreadsheetFile, Workbook } from '@oai/artifact-tool'

const outputDir = 'C:/Users/MI/Desktop/Data-clean-test-data'

let seed = 20260627
function rand() {
  seed = (seed * 1664525 + 1013904223) >>> 0
  return seed / 0x100000000
}

function pick(list) {
  return list[Math.floor(rand() * list.length)]
}

function chance(rate) {
  return rand() < rate
}

function pad(num) {
  return String(num).padStart(2, '0')
}

function dateAround(index) {
  const month = 1 + (index % 6)
  const day = 1 + (index % 27)
  const formats = [
    `2026-${pad(month)}-${pad(day)}`,
    `2026/${pad(month)}/${pad(day)}`,
    `2026.${pad(month)}.${pad(day)}`,
    `${pad(month)}/${pad(day)}/2026`,
    `2026年${month}月${day}日`
  ]
  return pick(formats)
}

function money(base = 1000) {
  const value = Math.round((base + rand() * base * 8) * 100) / 100
  return pick([String(value), value.toLocaleString('zh-CN'), `￥${value}`, `$${value}`, `${value} 元`])
}

function dirtyText(value) {
  if (chance(0.06)) return ''
  if (chance(0.08)) return ` ${value} `
  if (chance(0.05)) return `　${value}　`
  return value
}

function mixedList(items) {
  const separators = [',', '，', '、', '/', ' ']
  return items.slice(0, 1 + Math.floor(rand() * Math.min(3, items.length))).join(pick(separators))
}

function withDuplicates(rows, count = 3) {
  const result = rows.slice()
  for (let i = 0; i < count; i += 1) {
    result.push({ ...rows[Math.floor(rand() * rows.length)] })
  }
  return result
}

function toMatrix(rows, headers) {
  return [headers, ...rows.map(row => headers.map(header => row[header] ?? ''))]
}

function csvEscape(value) {
  const text = String(value ?? '')
  if (/[",\r\n]/.test(text)) return `"${text.replace(/"/g, '""')}"`
  return text
}

async function writeCsv(fileName, headers, rows) {
  const lines = toMatrix(rows, headers).map(row => row.map(csvEscape).join(','))
  await fs.writeFile(path.join(outputDir, fileName), `\uFEFF${lines.join('\n')}`, 'utf8')
}

async function writeXlsx(fileName, sheetName, headers, rows) {
  const workbook = Workbook.create()
  const sheet = workbook.worksheets.add(sheetName)
  const matrix = toMatrix(rows, headers)
  sheet.getRangeByIndexes(0, 0, matrix.length, headers.length).values = matrix
  sheet.freezePanes.freezeRows(1)
  const headerRange = sheet.getRangeByIndexes(0, 0, 1, headers.length)
  headerRange.format = {
    fill: '#F3F6FB',
    font: { bold: true, color: '#0F172A' },
    borders: { preset: 'all', style: 'thin', color: '#D9E2EF' }
  }
  sheet.getRangeByIndexes(0, 0, matrix.length, headers.length).format.borders = {
    preset: 'all',
    style: 'thin',
    color: '#E5EAF3'
  }
  sheet.getRangeByIndexes(0, 0, matrix.length, headers.length).format.autofitColumns()
  const output = await SpreadsheetFile.exportXlsx(workbook)
  await output.save(path.join(outputDir, fileName))
}

function salesOrders() {
  const regions = ['华东', '华南', '华北', '西南', '华中']
  const products = ['笔记本电脑', '显示器', '键盘', '鼠标', '打印机', '路由器']
  const channels = ['线上商城', '门店', '代理商', '企业采购']
  const rows = []
  for (let i = 1; i <= 1500; i += 1) {
    rows.push({
      订单编号: `SO2026${String(i).padStart(5, '0')}`,
      下单日期: chance(0.04) ? '' : dateAround(i),
      客户名称: dirtyText(`客户${1000 + i}`),
      地区: pick(regions),
      商品分类: mixedList([pick(products), pick(products), pick(products)]),
      销售渠道: pick(channels),
      数量: chance(0.03) ? '' : 1 + Math.floor(rand() * 20),
      销售金额: money(500),
      订单状态: pick(['已完成', '待发货', '已取消', '退货中'])
    })
  }
  return withDuplicates(rows, 8)
}

function studentScores() {
  const classes = ['软件2301', '软件2302', '计科2301', '大数据2301']
  const rows = []
  for (let i = 1; i <= 520; i += 1) {
    rows.push({
      学号: `2026${String(i).padStart(4, '0')}`,
      姓名: dirtyText(`学生${i}`),
      班级: pick(classes),
      性别: pick(['男', '女', '未知']),
      课程: pick(['数据库系统', 'Java Web', '数据结构', '操作系统']),
      平时成绩: chance(0.05) ? '' : Math.floor(55 + rand() * 45),
      期末成绩: chance(0.06) ? '' : Math.floor(45 + rand() * 55),
      考试日期: dateAround(i),
      备注: chance(0.12) ? mixedList(['迟交', '缺考', '补交', '正常']) : ''
    })
  }
  return withDuplicates(rows, 5)
}

function employeeAttendance() {
  const depts = ['研发部', '销售部', '财务部', '人事部', '运营部']
  const rows = []
  for (let i = 1; i <= 800; i += 1) {
    rows.push({
      员工编号: `EMP${String(1000 + (i % 180)).padStart(4, '0')}`,
      姓名: dirtyText(`员工${i % 180}`),
      部门: pick(depts),
      打卡日期: dateAround(i),
      上班时间: chance(0.04) ? '' : `${8 + Math.floor(rand() * 2)}:${pad(Math.floor(rand() * 60))}`,
      下班时间: chance(0.04) ? '' : `${17 + Math.floor(rand() * 3)}:${pad(Math.floor(rand() * 60))}`,
      考勤状态: pick(['正常', '迟到', '早退', '缺卡', '请假']),
      加班小时: chance(0.08) ? '' : Math.round(rand() * 4 * 10) / 10
    })
  }
  return withDuplicates(rows, 4)
}

function inventory() {
  const categories = ['办公用品', '数码配件', '耗材', '食品', '清洁用品']
  const rows = []
  for (let i = 1; i <= 1000; i += 1) {
    rows.push({
      SKU: `SKU-${String(i).padStart(5, '0')}`,
      商品名称: dirtyText(`${pick(categories)}-${i}`),
      分类: pick(categories),
      仓库: pick(['武汉仓', '上海仓', '广州仓', '成都仓']),
      库存数量: chance(0.03) ? '' : Math.floor(rand() * 1200),
      安全库存: 50 + Math.floor(rand() * 200),
      入库日期: dateAround(i),
      供应商: dirtyText(`供应商${1 + (i % 25)}`),
      标签: mixedList(['易碎', '常温', '加急', '低库存', '促销'])
    })
  }
  return withDuplicates(rows, 6)
}

function logistics() {
  const rows = []
  for (let i = 1; i <= 1200; i += 1) {
    rows.push({
      运单号: `LD${String(900000 + i)}`,
      发货日期: dateAround(i),
      发货城市: pick(['武汉', '上海', '广州', '北京', '成都', '杭州']),
      收货城市: pick(['长沙', '南京', '深圳', '天津', '重庆', '苏州']),
      承运商: pick(['顺丰', '中通', '京东物流', '德邦']),
      重量kg: chance(0.04) ? '' : Math.round((0.5 + rand() * 80) * 10) / 10,
      运费: money(20),
      配送状态: pick(['已签收', '运输中', '派送中', '异常件', '退回']),
      异常原因: chance(0.14) ? pick(['地址不详', '客户拒收', '天气影响', '破损']) : ''
    })
  }
  return withDuplicates(rows, 5)
}

function medicalAppointments() {
  const rows = []
  for (let i = 1; i <= 600; i += 1) {
    rows.push({
      预约编号: `AP${String(300000 + i)}`,
      预约日期: dateAround(i),
      患者姓名: dirtyText(`患者${i}`),
      年龄: chance(0.04) ? '' : 18 + Math.floor(rand() * 65),
      科室: pick(['内科', '外科', '眼科', '口腔科', '儿科', '皮肤科']),
      医生: pick(['王医生', '李医生', '张医生', '陈医生']),
      费用: money(80),
      就诊状态: pick(['已就诊', '未到诊', '已取消', '待支付']),
      症状标签: mixedList(['咳嗽', '发热', '头痛', '牙痛', '复诊'])
    })
  }
  return withDuplicates(rows, 4)
}

function survey() {
  const rows = []
  for (let i = 1; i <= 700; i += 1) {
    rows.push({
      问卷编号: `Q${String(i).padStart(5, '0')}`,
      提交时间: dateAround(i),
      用户类型: pick(['学生', '教师', '企业员工', '自由职业']),
      年龄段: pick(['18-24', '25-34', '35-44', '45以上']),
      满意度: chance(0.04) ? '' : 1 + Math.floor(rand() * 5),
      推荐意愿: chance(0.06) ? '' : 1 + Math.floor(rand() * 10),
      使用场景: mixedList(['学习', '办公', '数据分析', '报表整理', '答辩']),
      反馈内容: chance(0.1) ? '' : dirtyText(pick(['功能实用', '界面清晰', '希望更快', '导出方便', '清洗规则丰富']))
    })
  }
  return withDuplicates(rows, 3)
}

function finance() {
  const rows = []
  for (let i = 1; i <= 1000; i += 1) {
    const type = pick(['收入', '支出'])
    rows.push({
      流水号: `FT${String(600000 + i)}`,
      交易日期: dateAround(i),
      账户: pick(['基本户', '支付宝', '微信', '备用金']),
      收支类型: type,
      业务分类: pick(['销售回款', '采购付款', '工资', '差旅', '办公费', '退款']),
      金额: money(100),
      经办人: dirtyText(`经办人${i % 30}`),
      审核状态: pick(['已审核', '待审核', '驳回']),
      摘要: chance(0.12) ? '' : mixedList(['项目A', '项目B', '季度费用', '客户付款'])
    })
  }
  return withDuplicates(rows, 5)
}

function sensors() {
  const rows = []
  for (let i = 1; i <= 2000; i += 1) {
    rows.push({
      设备编号: `DEV-${String(1 + (i % 60)).padStart(3, '0')}`,
      采集时间: `2026-${pad(1 + (i % 6))}-${pad(1 + (i % 27))} ${pad(i % 24)}:${pad(i % 60)}:00`,
      区域: pick(['A区', 'B区', 'C区', 'D区']),
      温度: chance(0.03) ? '' : Math.round((18 + rand() * 18) * 10) / 10,
      湿度: chance(0.03) ? '' : Math.round((35 + rand() * 50) * 10) / 10,
      PM25: chance(0.04) ? '' : Math.floor(rand() * 180),
      状态: pick(['正常', '预警', '离线', '维护']),
      标签: mixedList(['室内', '室外', '高频', '低电量', '重点'])
    })
  }
  return withDuplicates(rows, 6)
}

function reviews() {
  const rows = []
  for (let i = 1; i <= 900; i += 1) {
    rows.push({
      评论编号: `RV${String(i).padStart(5, '0')}`,
      评论日期: dateAround(i),
      商品: pick(['耳机', '手机壳', '水杯', '背包', '充电器']),
      用户: dirtyText(`用户${i}`),
      评分: chance(0.05) ? '' : 1 + Math.floor(rand() * 5),
      情感倾向: pick(['正向', '中性', '负向']),
      关键词: mixedList(['质量好', '物流快', '价格高', '包装差', '值得买']),
      评论内容: chance(0.08) ? '' : dirtyText(pick(['整体不错', '还会回购', '一般般', '有瑕疵', '性价比高']))
    })
  }
  return withDuplicates(rows, 4)
}

function courseEnrollment() {
  const rows = []
  for (let i = 1; i <= 650; i += 1) {
    rows.push({
      选课编号: `CE${String(i).padStart(5, '0')}`,
      学生姓名: dirtyText(`学生${i}`),
      学院: pick(['计算机学院', '经管学院', '外语学院', '机械学院']),
      课程名称: pick(['数据库系统', 'Python数据分析', 'Web开发', '机器学习基础']),
      选课日期: dateAround(i),
      学分: pick([2, 3, 4]),
      成绩: chance(0.12) ? '' : Math.floor(50 + rand() * 50),
      课程标签: mixedList(['必修', '选修', '线上', '实验', '项目制'])
    })
  }
  return withDuplicates(rows, 4)
}

function restaurantOrders() {
  const rows = []
  for (let i = 1; i <= 850; i += 1) {
    rows.push({
      订单号: `RO${String(500000 + i)}`,
      下单时间: dateAround(i),
      门店: pick(['光谷店', '汉口店', '武昌店', '江夏店']),
      菜品: mixedList(['牛肉饭', '鸡腿饭', '沙拉', '咖啡', '甜品']),
      桌号: chance(0.05) ? '' : pick(['A01', 'A02', 'B01', 'B08', '外卖']),
      数量: 1 + Math.floor(rand() * 6),
      实付金额: money(15),
      支付方式: pick(['微信', '支付宝', '现金', '会员卡']),
      订单状态: pick(['已完成', '已退款', '制作中', '已取消'])
    })
  }
  return withDuplicates(rows, 5)
}

const datasets = [
  { file: '01_销售订单_1500行_混合分隔符.csv', type: 'csv', headers: ['订单编号', '下单日期', '客户名称', '地区', '商品分类', '销售渠道', '数量', '销售金额', '订单状态'], rows: salesOrders() },
  { file: '02_学生成绩_520行_空值重复.xlsx', type: 'xlsx', sheet: '学生成绩', headers: ['学号', '姓名', '班级', '性别', '课程', '平时成绩', '期末成绩', '考试日期', '备注'], rows: studentScores() },
  { file: '03_员工考勤_800行_时间格式.csv', type: 'csv', headers: ['员工编号', '姓名', '部门', '打卡日期', '上班时间', '下班时间', '考勤状态', '加班小时'], rows: employeeAttendance() },
  { file: '04_仓储库存_1000行_低库存标签.xlsx', type: 'xlsx', sheet: '仓储库存', headers: ['SKU', '商品名称', '分类', '仓库', '库存数量', '安全库存', '入库日期', '供应商', '标签'], rows: inventory() },
  { file: '05_物流配送_1200行_异常件.csv', type: 'csv', headers: ['运单号', '发货日期', '发货城市', '收货城市', '承运商', '重量kg', '运费', '配送状态', '异常原因'], rows: logistics() },
  { file: '06_医疗预约_600行_症状标签.xlsx', type: 'xlsx', sheet: '医疗预约', headers: ['预约编号', '预约日期', '患者姓名', '年龄', '科室', '医生', '费用', '就诊状态', '症状标签'], rows: medicalAppointments() },
  { file: '07_问卷反馈_700行_评分文本.csv', type: 'csv', headers: ['问卷编号', '提交时间', '用户类型', '年龄段', '满意度', '推荐意愿', '使用场景', '反馈内容'], rows: survey() },
  { file: '08_财务流水_1000行_金额格式.xlsx', type: 'xlsx', sheet: '财务流水', headers: ['流水号', '交易日期', '账户', '收支类型', '业务分类', '金额', '经办人', '审核状态', '摘要'], rows: finance() },
  { file: '09_设备传感器_2000行_大数据量.csv', type: 'csv', headers: ['设备编号', '采集时间', '区域', '温度', '湿度', 'PM25', '状态', '标签'], rows: sensors() },
  { file: '10_电商评论_900行_文本分类.csv', type: 'csv', headers: ['评论编号', '评论日期', '商品', '用户', '评分', '情感倾向', '关键词', '评论内容'], rows: reviews() },
  { file: '11_课程选课_650行_学分成绩.xlsx', type: 'xlsx', sheet: '课程选课', headers: ['选课编号', '学生姓名', '学院', '课程名称', '选课日期', '学分', '成绩', '课程标签'], rows: courseEnrollment() },
  { file: '12_餐饮订单_850行_支付方式.csv', type: 'csv', headers: ['订单号', '下单时间', '门店', '菜品', '桌号', '数量', '实付金额', '支付方式', '订单状态'], rows: restaurantOrders() }
]

await fs.rm(outputDir, { recursive: true, force: true })
await fs.mkdir(outputDir, { recursive: true })

for (const dataset of datasets) {
  if (dataset.type === 'csv') {
    await writeCsv(dataset.file, dataset.headers, dataset.rows)
  } else {
    await writeXlsx(dataset.file, dataset.sheet, dataset.headers, dataset.rows)
  }
}

const catalog = [
  '# Data Clean Web 测试数据说明',
  '',
  '这些文件用于测试通用数据文件处理与可视化分析平台，包含 CSV 与 Excel 两类格式。',
  '',
  '| 文件 | 行数 | 主要测试点 |',
  '| --- | ---: | --- |',
  ...datasets.map(item => `| ${item.file} | ${item.rows.length} | 空值、重复行、日期/金额格式、多分隔符或文本标签 |`),
  '',
  '建议测试顺序：上传文件 -> 数据预览 -> 数据清洗 -> 统计分析 -> 可视化图表 -> 分析报告 -> 批量导出。'
]
await fs.writeFile(path.join(outputDir, 'README_测试数据说明.md'), catalog.join('\n'), 'utf8')

console.log(`Generated ${datasets.length} files in ${outputDir}`)
