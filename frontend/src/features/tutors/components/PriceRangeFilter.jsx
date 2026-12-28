import * as Slider from '@radix-ui/react-slider'
import { formatCurrency } from '../../../shared/utils/formatters.js'
import './PriceRangeFilter.css'

const MIN_PRICE = 0
const MAX_PRICE = 100

function PriceRangeFilter({ minPrice, maxPrice, onPriceChange }) {
    const minimum = minPrice === '' ? MIN_PRICE : Number(minPrice)
    const maximum = maxPrice === '' ? MAX_PRICE : Number(maxPrice)

    function handleChange([minimum, maximum]) {
        onPriceChange(
            minimum === MIN_PRICE ? '' : String(minimum),
            maximum === MAX_PRICE ? '' : String(maximum)
        )
    }

    return (
        <div className="filter-field price-range-filter">
            <span>Price per lesson ($)</span>

            <Slider.Root
                className="price-slider"
                min={MIN_PRICE}
                max={MAX_PRICE}
                step={1}
                value={[minimum, maximum]}
                onValueChange={handleChange}
            >
                <Slider.Track className="price-slider-track">
                    <Slider.Range className="price-slider-range" />
                </Slider.Track>

                <Slider.Thumb
                    className="price-slider-thumb"
                    aria-label="Minimum price in US dollars"
                />
                <Slider.Thumb
                    className="price-slider-thumb"
                    aria-label="Maximum price in US dollars"
                />
            </Slider.Root>

            <div className="price-range-values">
                <span>{formatCurrency(minimum)}</span>
                <span>
                    {formatCurrency(maximum)}{maxPrice === '' ? '+' : ''}
                </span>
            </div>
        </div>
    )
}

export default PriceRangeFilter
