package com.aidandevelops.tethercrumbs.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Runs the text of {@code wiggle()} in {@code ribbon.vsh}, so that what Java works out can be compared with the shader
 * itself. Knows just as much GLSL as that function uses, and fails on anything else.
 */
final class ShaderWiggle {
	private static final Pattern CONSTANT = Pattern.compile("const float (\\w+) = ([^;]+);");
	private static final Pattern FUNCTION = Pattern.compile("vec2 wiggle\\(\\) \\{\\n(.*?)\\n\\}", Pattern.DOTALL);
	private static final Pattern GUARD =
			Pattern.compile("if \\(PathDistance < 0\\.0\\) \\{\\s*return vec2\\(0\\.0\\);\\s*\\}");
	private static final Pattern VARIABLE = Pattern.compile("float (\\w+) = (.+)");
	private static final Pattern TOKEN = Pattern.compile("\\s*([\\w.]+|[-+*/(),])");

	private final String shader;
	private final Map<String, Double> values = new HashMap<>();
	private Matcher tokens;
	private String token;

	ShaderWiggle() throws IOException {
		try (InputStream file = RibbonShape.class.getResourceAsStream("/assets/tethercrumbs/shaders/core/ribbon.vsh")) {
			assertNotNull(file);
			shader = new String(file.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	/** The lift, for a line that reaches an anchor. */
	double lift(double place, double length, double hopDistance, double height, double waveLength, double phase) {
		values.clear();
		Matcher constants = CONSTANT.matcher(shader);
		while (constants.find()) {
			values.put(constants.group(1), evaluate(constants.group(2)));
		}
		values.put("PlaceLength.x", place);
		values.put("PlaceLength.y", length / values.get("MAX_LENGTH"));
		values.put("HopDistance", hopDistance);
		values.put("HopDirection", 1.0);
		values.put("WiggleHeight", height);
		values.put("WiggleLength", waveLength);
		values.put("WigglePhase", phase);

		Matcher function = FUNCTION.matcher(shader);
		assertTrue(function.find());
		Matcher guard = GUARD.matcher(function.group(1).replaceAll("//.*", ""));
		assertTrue(guard.find());
		String[] statements = guard.replaceFirst("").strip().split(";\\s*");
		for (int i = 0; i < statements.length - 1; i++) {
			Matcher variable = VARIABLE.matcher(statements[i]);
			assertTrue(variable.matches(), statements[i]);
			values.put(variable.group(1), evaluate(variable.group(2)));
		}
		assertEquals("return vec2(lift, slope)", statements[statements.length - 1]);
		return values.get("lift");
	}

	private double evaluate(String expression) {
		tokens = TOKEN.matcher(expression);
		next();
		double value = sum();
		assertEquals("", token, expression);
		return value;
	}

	private void next() {
		token = tokens.lookingAt() ? tokens.group(1) : "";
		tokens.region(token.isEmpty() ? tokens.regionStart() : tokens.end(), tokens.regionEnd());
	}

	private boolean take(String expected) {
		if (!token.equals(expected)) {
			return false;
		}
		next();
		return true;
	}

	private double sum() {
		double value = product();
		while (true) {
			if (take("+")) {
				value += product();
			} else if (take("-")) {
				value -= product();
			} else {
				return value;
			}
		}
	}

	private double product() {
		double value = operand();
		while (true) {
			if (take("*")) {
				value *= operand();
			} else if (take("/")) {
				value /= operand();
			} else {
				return value;
			}
		}
	}

	private double operand() {
		if (take("(")) {
			double value = sum();
			assertTrue(take(")"));
			return value;
		}
		String name = token;
		next();
		if (!take("(")) {
			return Character.isDigit(name.charAt(0)) ? Double.parseDouble(name) : values.get(name);
		}
		double first = sum();
		double value = switch (name) {
			case "sin" -> Math.sin(first);
			case "cos" -> Math.cos(first);
			case "fract" -> first - Math.floor(first);
			case "max" -> {
				assertTrue(take(","));
				yield Math.max(first, sum());
			}
			default -> throw new AssertionError("Not known here: " + name);
		};
		assertTrue(take(")"));
		return value;
	}
}
