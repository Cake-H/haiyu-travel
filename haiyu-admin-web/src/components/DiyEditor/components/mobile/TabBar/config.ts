import { DiyComponent } from '@/components/DiyEditor/util'

/** 底部导航菜单属性 */
export interface TabBarProperty {
  // 选项列表
  items: TabBarItemProperty[]
  // 主题
  theme: string
  // 样式
  style: TabBarStyle
}

// 选项属性
export interface TabBarItemProperty {
  // 标签文字
  text: string
  // 链接
  url: string
  // 默认图标链接
  iconUrl: string
  // 选中的图标链接
  activeIconUrl: string
}

// 样式
export interface TabBarStyle {
  // 背景类型
  bgType: 'color' | 'img'
  // 背景颜色
  bgColor: string
  // 图片链接
  bgImg: string
  // 默认颜色
  color: string
  // 选中的颜色
  activeColor: string
}

// 定义组件
const tabPaths = [
  'M3 10 12 3 21 10V21H15V14H9V21H3Z',
  'M3 3H10V10H3ZM14 3H21V10H14ZM3 14H10V21H3ZM14 14H21V21H14Z',
  'M2 4H5L8 16H19L22 7H6M9 20h.5m8.5 0h.5',
  'M5 21a7 7 0 1 1 14 0M16 7a4 4 0 1 1-8 0a4 4 0 1 1 8 0'
]

function tabIcon(index: number, active = false) {
  const color = active ? '#08756b' : '#485e5c'
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="48" height="48"><path d="${tabPaths[index]}" fill="none" stroke="${color}" stroke-linecap="round" stroke-linejoin="round" stroke-width="2"/></svg>`
  return 'data:image/svg+xml,' + encodeURIComponent(svg)
}

export const component = {
  id: 'TabBar',
  name: '底部导航',
  icon: 'fluent:table-bottom-row-16-filled',
  property: {
    theme: 'jade',
    style: {
      bgType: 'color',
      bgColor: '#fff',
      color: '#282828',
      activeColor: '#08756b'
    },
    items: [
      {
        text: '首页',
        url: '/pages/index/index',
        iconUrl: tabIcon(0),
        activeIconUrl: tabIcon(0, true)
      },
      {
        text: '分类',
        url: '/pages/index/category?id=3',
        iconUrl: tabIcon(1),
        activeIconUrl: tabIcon(1, true)
      },
      {
        text: '购物车',
        url: '/pages/index/cart',
        iconUrl: tabIcon(2),
        activeIconUrl: tabIcon(2, true)
      },
      {
        text: '我的',
        url: '/pages/index/user',
        iconUrl: tabIcon(3),
        activeIconUrl: tabIcon(3, true)
      }
    ]
  }
} as DiyComponent<TabBarProperty>

export const THEME_LIST = [
  { id: 'jade', name: '云岫青', icon: 'icon-park-twotone:theme', color: '#08756b' },
  { id: 'red', name: '中国红', icon: 'icon-park-twotone:theme', color: '#d10019' },
  { id: 'orange', name: '桔橙', icon: 'icon-park-twotone:theme', color: '#f37b1d' },
  { id: 'gold', name: '明黄', icon: 'icon-park-twotone:theme', color: '#fbbd08' },
  { id: 'green', name: '橄榄绿', icon: 'icon-park-twotone:theme', color: '#8dc63f' },
  { id: 'cyan', name: '天青', icon: 'icon-park-twotone:theme', color: '#1cbbb4' },
  { id: 'blue', name: '海蓝', icon: 'icon-park-twotone:theme', color: '#0081ff' },
  { id: 'purple', name: '姹紫', icon: 'icon-park-twotone:theme', color: '#6739b6' },
  { id: 'brightRed', name: '嫣红', icon: 'icon-park-twotone:theme', color: '#e54d42' },
  { id: 'forestGreen', name: '森绿', icon: 'icon-park-twotone:theme', color: '#39b54a' },
  { id: 'mauve', name: '木槿', icon: 'icon-park-twotone:theme', color: '#9c26b0' },
  { id: 'pink', name: '桃粉', icon: 'icon-park-twotone:theme', color: '#e03997' },
  { id: 'brown', name: '棕褐', icon: 'icon-park-twotone:theme', color: '#a5673f' },
  { id: 'grey', name: '玄灰', icon: 'icon-park-twotone:theme', color: '#8799a3' },
  { id: 'gray', name: '草灰', icon: 'icon-park-twotone:theme', color: '#aaaaaa' },
  { id: 'black', name: '墨黑', icon: 'icon-park-twotone:theme', color: '#333333' }
]
