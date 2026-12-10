import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { PageHeader, Progress } from './UI'

describe('shared interface components', () => {
  it('renders the page hierarchy and supporting text', () => {
    render(<PageHeader eyebrow="Раздел" title="Финансы" text="Пояснение" />)
    expect(screen.getByRole('heading', { name: 'Финансы' })).toBeInTheDocument()
    expect(screen.getByText('Раздел')).toBeInTheDocument()
    expect(screen.getByText('Пояснение')).toBeInTheDocument()
  })

  it('caps visual progress at one hundred percent while preserving the actual label', () => {
    const { container } = render(<Progress value={128} label="Бюджет" />)
    expect(screen.getByText('128%')).toBeInTheDocument()
    expect(container.querySelector('.progress-track span')).toHaveStyle({ width: '100%' })
  })
})

