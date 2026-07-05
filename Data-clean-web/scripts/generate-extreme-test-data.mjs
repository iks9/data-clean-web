import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __filename = fileURLToPath(import.meta.url)
const __dirname = path.dirname(__filename)
const workspaceRoot = path.resolve(__dirname, '..', '..')
const outputDir = path.join(workspaceRoot, 'Data-clean-test-data', 'extreme-tests')

fs.mkdirSync(outputDir, { recursive: true })

function csvEscape(value) {
  const text = value === null || value === undefined ? '' : String(value)
  if (/[",\r\n]/.test(text)) {
    return `"${text.replaceAll('"', '""')}"`
  }
  return text
}

function writeDelimited(fileName, headers, rowCount, buildRow, delimiter = ',') {
  const filePath = path.join(outputDir, fileName)
  const stream = fs.createWriteStream(filePath, { encoding: 'utf8' })
  stream.write(`${headers.map(csvEscape).join(delimiter)}\n`)
  for (let i = 1; i <= rowCount; i += 1) {
    stream.write(`${buildRow(i).map(csvEscape).join(delimiter)}\n`)
  }
  stream.end()
  return new Promise(resolve => stream.on('finish', () => resolve(filePath)))
}

const categories = ['销售', '财务', '医疗', '教育', '物流', '设备', '电商', '餐饮']
const cities = ['北京', '上海', '广州', '深圳', '杭州', '成都', '武汉', '西安', '南京', '苏州']
const names = ['张伟', '王芳', '李娜', '刘洋', '陈静', '杨磊', '赵敏', '黄强', '周杰', '吴婷']
const badDates = ['2026/13/40', '0000-00-00', 'not-a-date', '2026年7月5日', '07-05-2026', '20260705']

function pick(list, index) {
  return list[index % list.length]
}

function pad(value, size = 6) {
  return String(value).padStart(size, '0')
}

function amount(i) {
  if (i % 97 === 0) return '-999999999.99'
  if (i % 89 === 0) return '1.23E+12'
  if (i % 53 === 0) return '￥ 12,345.67'
  return (Math.sin(i) * 50000 + i * 3.17).toFixed(2)
}

const jobs = []

jobs.push(writeDelimited(
  '13_大文件_50000行_批量清洗压力.csv',
  ['订单ID', '业务线', '城市', '客户等级', '金额', '折扣率', '下单日期', '状态', '备注', '标签'],
  50000,
  i => [
    `ORD-${pad(i, 8)}`,
    pick(categories, i),
    pick(cities, i * 3),
    i % 11 === 0 ? '' : `L${(i % 5) + 1}`,
    amount(i),
    i % 17 === 0 ? '未知' : `${(i % 35) / 100}`,
    i % 29 === 0 ? pick(badDates, i) : `2026-07-${String((i % 28) + 1).padStart(2, '0')}`,
    i % 19 === 0 ? '  待处理  ' : (i % 7 === 0 ? '重复待确认' : '已入库'),
    i % 23 === 0 ? '包含,逗号和"引号"的备注' : `批量测试第${i}行`,
    i % 13 === 0 ? '高风险|需复核|异常' : '正常'
  ]
))

const wideHeaders = Array.from({ length: 200 }, (_, index) => `字段_${String(index + 1).padStart(3, '0')}`)
jobs.push(writeDelimited(
  '14_宽表_200列_字段画像压力.csv',
  wideHeaders,
  1000,
  i => wideHeaders.map((_, index) => {
    if ((i + index) % 41 === 0) return ''
    if (index % 9 === 0) return amount(i + index)
    if (index % 7 === 0) return pick(cities, i + index)
    if (index % 5 === 0) return `2026-07-${String(((i + index) % 28) + 1).padStart(2, '0')}`
    return `值_${i}_${index + 1}`
  })
))

jobs.push(writeDelimited(
  '15_极端脏数据_空值重复异常格式.csv',
  ['记录ID', '姓名', '手机号', '金额', '日期', '字段A', '字段B', '字段C', '备注'],
  5000,
  i => {
    const duplicateKey = i % 20 === 0 ? i - 1 : i
    return [
      `DIRTY-${pad(duplicateKey)}`,
      i % 31 === 0 ? '　张　三　' : pick(names, i),
      i % 37 === 0 ? '138****0000' : `13${String(800000000 + i).slice(0, 9)}`,
      i % 43 === 0 ? 'abc金额' : amount(i),
      i % 27 === 0 ? pick(badDates, i) : `2026/07/${String((i % 28) + 1).padStart(2, '0')}`,
      i % 9 === 0 ? '' : `A${i}`,
      i % 11 === 0 ? 'NULL' : `B${i}`,
      i % 13 === 0 ? 'undefined' : `C${i}`,
      i % 17 === 0 ? '含有不可见字符\t和换行标记' : '普通备注'
    ]
  }
))

jobs.push(writeDelimited(
  '16_敏感信息_脱敏规则压力.csv',
  ['用户ID', '姓名', '手机号', '身份证号', '银行卡号', '地址', '邮箱', '备注'],
  3000,
  i => [
    `USER-${pad(i)}`,
    pick(names, i),
    `1${[3, 5, 7, 8][i % 4]}${String(100000000 + i * 97).slice(0, 9)}`,
    `110101${1990 + (i % 25)}${String((i % 12) + 1).padStart(2, '0')}${String((i % 28) + 1).padStart(2, '0')}${String(1000 + i).slice(-4)}`,
    `622202${String(1000000000000 + i * 113)}`,
    `${pick(cities, i)}市${pick(['朝阳区', '浦东新区', '天河区', '南山区', '高新区'], i)}测试路${i}号`,
    `user${i}@example.com`,
    i % 23 === 0 ? '需要脱敏复核' : '正常'
  ]
))

jobs.push(writeDelimited(
  '17_TXT制表符_中文混合字段.txt',
  ['设备ID', '采集时间', '温度', '湿度', '电压', '状态', '原始报文'],
  2000,
  i => [
    `DEV-${pad(i)}`,
    i % 50 === 0 ? pick(badDates, i) : `2026-07-05 ${String(i % 24).padStart(2, '0')}:${String(i % 60).padStart(2, '0')}:00`,
    i % 41 === 0 ? '' : (20 + (i % 170) / 10).toFixed(1),
    i % 37 === 0 ? '湿度异常' : (40 + (i % 600) / 10).toFixed(1),
    i % 29 === 0 ? '-1' : (3.2 + (i % 80) / 100).toFixed(2),
    i % 13 === 0 ? '告警' : '正常',
    `AA55-${pad(i, 8)}-${i % 255}`
  ],
  '\t'
))

jobs.push(writeDelimited(
  '18_超长文本_评论日志_换行引号.csv',
  ['评论ID', '用户', '评分', '评论内容', '关键词', '创建时间'],
  2000,
  i => [
    `CMT-${pad(i)}`,
    `访客_${i}`,
    i % 17 === 0 ? '' : (i % 5) + 1,
    i % 19 === 0
      ? `这是一段包含换行的长评论\n第二行包含逗号, 引号" 和特殊符号 #${i}`
      : `这是一段用于测试超长文本字段的评论内容，编号 ${i}，重复片段：${'数据清洗'.repeat((i % 12) + 1)}`,
    i % 7 === 0 ? '服务|质量|复购' : '普通',
    `2026-07-${String((i % 28) + 1).padStart(2, '0')} ${String(i % 24).padStart(2, '0')}:30:00`
  ]
))

jobs.push(writeDelimited(
  '19_数值边界_负数科学计数大金额.csv',
  ['流水ID', '账户', '收入', '支出', '余额', '税率', '汇率', '是否异常'],
  3000,
  i => [
    `FIN-${pad(i)}`,
    `ACCT-${pad(i % 300)}`,
    i % 97 === 0 ? '9.99E+18' : (i * 1234.567).toFixed(3),
    i % 89 === 0 ? '-8888888888.88' : (i * 87.65).toFixed(2),
    i % 53 === 0 ? 'Infinity' : (1000000 + i * 47.11).toFixed(2),
    i % 31 === 0 ? '百分之十' : `${(i % 45) / 100}`,
    i % 43 === 0 ? 'N/A' : (6.8 + (i % 100) / 1000).toFixed(4),
    i % 47 === 0 ? '是' : '否'
  ]
))

jobs.push(writeDelimited(
  '20_日期混合_多格式时区异常.csv',
  ['事件ID', '开始时间', '结束时间', '时区', '业务日期', '处理耗时秒', '状态'],
  3000,
  i => [
    `TIME-${pad(i)}`,
    i % 10 === 0 ? `2026/07/${String((i % 28) + 1).padStart(2, '0')}` : `2026-07-${String((i % 28) + 1).padStart(2, '0')}T${String(i % 24).padStart(2, '0')}:00:00+08:00`,
    i % 37 === 0 ? pick(badDates, i) : `2026-07-${String((i % 28) + 1).padStart(2, '0')} ${String((i + 2) % 24).padStart(2, '0')}:15:00`,
    pick(['Asia/Shanghai', 'UTC', '+08:00', 'GMT+8', '未知'], i),
    i % 29 === 0 ? '昨天' : `202607${String((i % 28) + 1).padStart(2, '0')}`,
    i % 23 === 0 ? '-1' : i % 10000,
    i % 41 === 0 ? '时间异常' : '正常'
  ]
))

jobs.push(writeDelimited(
  '21_窄表_100000行_分页预览压力.csv',
  ['ID', '分组', '数值', '日期', '状态'],
  100000,
  i => [
    `NARROW-${pad(i, 9)}`,
    `G${i % 100}`,
    i % 997 === 0 ? '' : i * 7,
    `2026-07-${String((i % 28) + 1).padStart(2, '0')}`,
    i % 211 === 0 ? '异常' : '正常'
  ]
))

const outputs = await Promise.all(jobs)
console.log(outputs.join('\n'))
