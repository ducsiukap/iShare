import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { createMemoryRouter, Link, RouterProvider } from 'react-router'
import { afterEach, describe, expect, it } from 'vitest'
import { LeaveGuard } from './LeaveGuard'

function app(active: boolean) {
  const router = createMemoryRouter([
    {
      path: '/a',
      element: (
        <>
          <Link to="/b">sang b</Link>
          <LeaveGuard
            active={active}
            confirm={({ proceed, stay }) => (
              <div role="alertdialog">
                <button onClick={stay}>ở lại</button>
                <button onClick={proceed}>đi tiếp</button>
              </div>
            )}
          />
        </>
      ),
    },
    { path: '/b', element: <p>trang b</p> },
  ], { initialEntries: ['/a'] })
  render(<RouterProvider router={router} />)
  return router
}

afterEach(cleanup)

describe('LeaveGuard', () => {
  it('lets the user go when nothing is typed', async () => {
    const router = app(false)
    fireEvent.click(screen.getByText('sang b'))
    await waitFor(() => expect(router.state.location.pathname).toBe('/b'))
  })

  it('blocks leaving the page while something is typed, and stays on request', async () => {
    const router = app(true)
    fireEvent.click(screen.getByText('sang b'))
    fireEvent.click(await screen.findByText('ở lại'))
    await waitFor(() => expect(screen.queryByRole('alertdialog')).toBeNull())
    expect(router.state.location.pathname).toBe('/a')
  })

  it('goes on when the user agrees to lose it', async () => {
    const router = app(true)
    fireEvent.click(screen.getByText('sang b'))
    fireEvent.click(await screen.findByText('đi tiếp'))
    await waitFor(() => expect(router.state.location.pathname).toBe('/b'))
  })
})
