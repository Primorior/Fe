package com.niccholaspage.Fe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class PhrasesTest
{
	private static String plainOf(Phrases phrase, String... params)
	{
		return PlainTextComponentSerializer.plainText().serialize(phrase.parse(params));
	}
	@Test
	void configNameIsLowercased()
	{
		assertEquals("you_have", Phrases.YOU_HAVE.getConfigName());
	}
	@Test
	void categorizedConfigNameUsesDot()
	{
		assertEquals("command.balance", Phrases.COMMAND_BALANCE.getConfigName());
	}
	@Test
	void plainReplacesParameters()
	{
		assertEquals("Alice has 5 Fe", Phrases.ACCOUNT_HAS.plain("Alice", "5 Fe"));
	}
	@Test
	void missingParametersStayUntouched()
	{
		assertEquals("$1 has $2", Phrases.ACCOUNT_HAS.plain());
	}
	@Test
	void parseStripsMiniMessageTags()
	{
		assertEquals("You have 5", plainOf(Phrases.YOU_HAVE, "5"));
	}
	@Test
	void messageCanBeOverridden()
	{
		final String original = Phrases.YOU_HAVE.plain();
		try
		{
			Phrases.YOU_HAVE.setMessage("Balance: $1");
			assertEquals("Balance: 5", Phrases.YOU_HAVE.plain("5"));
			assertTrue(plainOf(Phrases.YOU_HAVE, "5").equals("Balance: 5"));
		} finally
		{
			Phrases.YOU_HAVE.reset();
			assertEquals(original, Phrases.YOU_HAVE.plain());
		}
	}
}
