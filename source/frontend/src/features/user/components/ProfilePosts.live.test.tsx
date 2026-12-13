import { render, screen, cleanup } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, it } from 'vitest'
import { API_ORIGIN } from '@/shared/apiOrigin'
import { ProfilePosts } from './ProfilePosts'
afterEach(cleanup)
it.skipIf(import.meta.env.VITE_USER_COMPLETION_LIVE !== '1')('renders the running backend profile-post response without a transport mock',async()=>{
 expect(API_ORIGIN).toBe('http://localhost:18080')
 render(<MemoryRouter><ProfilePosts userId={3} tab="posts" /></MemoryRouter>)
 expect((await screen.findByText('Bài viết tích hợp hồ sơ',{}, {timeout:10000})).getAttribute('href')).toBe('/posts/1')
 const response=await fetch(`${import.meta.env.VITE_API_ORIGIN}/api/v1/users/3/posts?tab=deleted`)
 expect(response.status).toBe(403)
},15000)
