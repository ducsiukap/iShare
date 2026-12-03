// fetch trong api.ts của feature: hợp lệ
export const getPost = (id: number) => fetch(`/api/v1/posts/${id}`)
