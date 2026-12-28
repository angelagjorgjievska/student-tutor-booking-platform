import { ChevronLeft, ChevronRight } from 'lucide-react'
import './Pagination.css'

function getVisiblePages(page, totalPages) {
    if (totalPages <= 7) {
        return Array.from({ length: totalPages }, (_, index) => index)
    }

    const lastPage = totalPages - 1

    if (page <= 2) {
        return [0, 1, 2, 3, 'end-gap', lastPage - 1, lastPage]
    }

    if (page >= lastPage - 2) {
        return [0, 1, 'start-gap', lastPage - 3, lastPage - 2, lastPage - 1, lastPage]
    }

    return [0, 'start-gap', page - 1, page, page + 1, 'end-gap', lastPage]
}

function Pagination({
                        page,
                        totalPages,
                        onPageChange,
                        disabled = false,
                        label = 'Pages',
                    }) {

    if (totalPages < 1) return null

    const visiblePages = getVisiblePages(page, totalPages)

    return (
        <nav className="pagination" aria-label={label}>
            <button
                type="button"
                aria-label="Previous page"
                disabled={disabled || page === 0}
                onClick={() => onPageChange(page - 1)}
            >
                <ChevronLeft size={18} aria-hidden="true" />
            </button>

            {visiblePages.map((item) => {
                if (typeof item === 'string') {
                    return (
                        <span key={item} className="pagination-gap" aria-hidden="true">
                            …
                        </span>
                    )
                }

                const isCurrent = item === page

                return (
                    <button
                        key={item}
                        type="button"
                        aria-label={`Page ${item + 1}`}
                        aria-current={isCurrent ? 'page' : undefined}
                        disabled={disabled}
                        onClick={() => {
                            if (!isCurrent) onPageChange(item)
                        }}
                    >
                        {item + 1}
                    </button>
                )
            })}

            <button
                type="button"
                aria-label="Next page"
                disabled={disabled || page >= totalPages - 1}
                onClick={() => onPageChange(page + 1)}
            >
                <ChevronRight size={18} aria-hidden="true" />
            </button>
        </nav>
    )
}

export default Pagination