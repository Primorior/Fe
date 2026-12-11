package com.niccholaspage.Fe;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.niccholaspage.Fe.API.FeAPI;
import org.junit.jupiter.api.Test;

class MoneyRoundingTest
{
	@Test
	void roundsToTwoDecimals()
	{
		assertEquals(1.24, FeAPI.roundMoney(1.237));
		assertEquals(1234.57, FeAPI.roundMoney(1234.567));
	}
	@Test
	void keepsWholeNumbers()
	{
		assertEquals(2.0, FeAPI.roundMoney(2.0));
		assertEquals(100.0, FeAPI.roundMoney(100.0));
	}
	@Test
	void keepsShortValuesUnchanged()
	{
		assertEquals(1.2, FeAPI.roundMoney(1.2));
		assertEquals(1.23, FeAPI.roundMoney(1.2345678));
	}
}
