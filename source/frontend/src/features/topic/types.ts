/** Trạng thái Tag từ backend (`vn.ishare.topic.enums.TagStatus`). */
export type TagStatus = 'ACTIVE' | 'DISABLED'

/** Hai lệnh đối xứng trên SCR-M05-04 (không toggle). */
export type TagStateAction = 'DISABLE' | 'ENABLE'

export interface ModTagFilter {
  query?: string
}

/** Một dòng Tag trong bảng quản lý Mod/Admin (`GET /api/v1/mod/tags`). */
export interface ModTagItem {
  id: number
  name: string
  status: TagStatus
  postCount: number
}

/** Kết quả trả về sau khi vô hiệu hóa hoặc kích hoạt lại Tag. */
export interface TagView {
  id: number
  name: string
  status: TagStatus
}

export interface TagDialogTarget {
  tag: ModTagItem
  action: TagStateAction
}

export interface DialogError {
  title: string
  detail: string
  fieldError?: string | null
}
