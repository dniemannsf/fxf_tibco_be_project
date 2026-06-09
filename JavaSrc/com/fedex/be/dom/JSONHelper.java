package com.fedex.be.dom;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Stack;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.tibco.be.functions.property.PropertyArrayHelper;
import com.tibco.be.functions.property.PropertyHelper;
import com.tibco.cep.kernel.service.logging.Level;
import com.tibco.cep.kernel.service.logging.LogManagerFactory;
import com.tibco.cep.kernel.service.logging.Logger;
import com.tibco.cep.runtime.model.TypeManager;
import com.tibco.cep.runtime.model.element.Concept;
import com.tibco.cep.runtime.model.element.ContainedConcept;
import com.tibco.cep.runtime.model.element.Property;
import com.tibco.cep.runtime.model.element.PropertyArray;
import com.tibco.cep.runtime.model.element.PropertyArrayBoolean;
import com.tibco.cep.runtime.model.element.PropertyArrayConceptReference;
import com.tibco.cep.runtime.model.element.PropertyArrayContainedConcept;
import com.tibco.cep.runtime.model.element.PropertyArrayDateTime;
import com.tibco.cep.runtime.model.element.PropertyArrayDouble;
import com.tibco.cep.runtime.model.element.PropertyArrayInt;
import com.tibco.cep.runtime.model.element.PropertyArrayLong;
import com.tibco.cep.runtime.model.element.PropertyArrayString;
import com.tibco.cep.runtime.model.element.PropertyAtom;
import com.tibco.cep.runtime.model.element.PropertyAtomBoolean;
import com.tibco.cep.runtime.model.element.PropertyAtomConcept;
import com.tibco.cep.runtime.model.element.PropertyAtomConceptReference;
import com.tibco.cep.runtime.model.element.PropertyAtomContainedConcept;
import com.tibco.cep.runtime.model.element.PropertyAtomDateTime;
import com.tibco.cep.runtime.model.element.PropertyAtomDouble;
import com.tibco.cep.runtime.model.element.PropertyAtomInt;
import com.tibco.cep.runtime.model.element.PropertyAtomLong;
import com.tibco.cep.runtime.model.element.PropertyAtomString;
import com.tibco.cep.runtime.model.element.impl.ConceptImpl;
import com.tibco.cep.runtime.session.RuleSessionManager;

public class JSONHelper {
	private static final Logger LOGGER = LogManagerFactory.getLogManager().getLogger(JSONHelper.class);

	public String serializeToJSON(Concept concept, boolean pretty) throws IOException {
		ObjectMapper mapper = new ObjectMapper();
		if (pretty) {
			mapper.configure(SerializationFeature.INDENT_OUTPUT, true);
		}
		mapper.setSerializationInclusion(JsonInclude.Include.NON_EMPTY);

		return mapper.writeValueAsString(propertyMap(concept));
	}

	private Map<String, Object> propertyMap(Concept concept) {
		LinkedHashMap<String, Object> propMap = new LinkedHashMap<String, Object>();
		for (Property prop : ((ConceptImpl) concept).getProperties()) {
			String name = prop.getName();
			if ("idField".equals(name)) {
				name = "id";
			}
			Object value = getPropertyValue(prop);
			if (value != null) {
				propMap.put(name, value);
			}
		}
		return propMap;
	}

	/**
	 * convert a concept property to Map entry value for JSON serialization
	 * 
	 * @param property
	 * @return
	 */
	private Object getPropertyValue(Property property) {
		if (null == property) {
			return null;
		}
		Object value = null;
		if (property instanceof PropertyArray) {
			ArrayList<Object> propArray = new ArrayList<Object>();
			for (PropertyAtom pa : ((PropertyArray) property).toArray()) {
				if (pa != null) {
					Object item = getPropertyValue(pa);
					if (item != null) {
						propArray.add(item);
					}
				}
			}
			if (!propArray.isEmpty()) {
				value = propArray;
			}
		} else if (property instanceof PropertyAtomConcept) {
			Concept obj = ((PropertyAtomConcept) property).getConcept();
			if (obj != null) {
				value = propertyMap(obj);
			}
		} else if (property instanceof PropertyAtomDateTime) {
			Calendar cal = ((PropertyAtomDateTime) property).getDateTime();
			if (cal != null) {
				SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
				value = df.format(cal.getTime());
			}
		} else if (property instanceof PropertyAtomString) {
			String text = ((PropertyAtomString) property).getString();
			if (text != null && !text.isEmpty()) {
				value = text;
			}
		} else if (property instanceof PropertyAtom) {
			Object data = ((PropertyAtom) property).getValue();
			if (data != null) {
				value = data;
			}
		} else {
			LOGGER.log(Level.INFO, "Cannot process property %s of type %s", property.getName(),
					property.getClass().getName());
		}
		return value;
	}

	/******** parse JSON and create Concept instance ********/
	private JsonParser parser = null;
	private Stack<Object> objectStack = null;
	private String skipField = null;

	public Concept deserializeToConcept(String uri, String json) throws Exception {
		this.objectStack = new Stack<Object>();
		Concept root = createConcept(uri);
		if (null == root) {
			// cannot construct specified root concept
			LOGGER.log(Level.WARN, "Cannot create concept of type %s", uri);					
			return null;
		} else {
			objectStack.push(root);
		}
		
		JsonFactory factory = new JsonFactory();
		parser = factory.createParser(json);

		while (!parser.isClosed()) {
			JsonToken token = parser.nextToken();
			if (token != null) {
				switch (token) {
				case VALUE_TRUE:
				case VALUE_FALSE:
					setPropertyValue(String.valueOf(parser.getBooleanValue()));
					break;
				case VALUE_NUMBER_INT:
					setPropertyValue(String.valueOf(parser.getLongValue()));
					break;
				case VALUE_NUMBER_FLOAT:
					setPropertyValue(String.valueOf(parser.getDoubleValue()));
					break;
				case VALUE_STRING:
					setPropertyValue(parser.getText());
					break;
				case VALUE_NULL:
					setPropertyValue(null);
					break;
				case FIELD_NAME:
					startField(parser.getCurrentName());
					break;
				case START_OBJECT:
					startObject();
					break;
				case END_OBJECT:
					endObject();
					break;
				case START_ARRAY:
					startArray();
					break;
				case END_ARRAY:
					endArray();
					break;
				default:
					break;
				}
			}
		}
		parser.close();
		
		return root;
	}
	
	private void startObject() throws IOException {
		if (skipField != null) {
			LOGGER.log(Level.INFO, "Start skip JSON object %s", skipField);
			parser.skipChildren();
			return;
		}
		Property prop = currentProperty();
		if (prop != null && prop instanceof Property.PropertyConcept) {
			// create concept for the property
			Concept cons = createConcept(getPropertyConceptType(prop));
			if (null == cons) {
				LOGGER.log(Level.WARN, "JSON object is not defined as concept for property %s", prop.getName());					
				parser.skipChildren();
			} else {
				this.objectStack.push(cons);
				// set obj property to cons
				if (prop instanceof PropertyAtomContainedConcept) {
					PropertyHelper.setContainedConcept((PropertyAtomContainedConcept) prop, (ContainedConcept) cons, 0);
				} else if (prop instanceof PropertyAtomConceptReference) {
					PropertyHelper.setConceptReference((PropertyAtomConceptReference) prop, cons, 0);
				} else if (prop instanceof PropertyArrayContainedConcept) {
					PropertyArrayHelper.appendContainedConcept((PropertyArrayContainedConcept) prop, (ContainedConcept) cons, 0);
				} else if (prop instanceof PropertyArrayConceptReference) {
					PropertyArrayHelper.appendConceptReference((PropertyArrayConceptReference) prop, cons, 0);
				}
			}
		}
	}
	
	private void endObject() {
		if (skipField != null) {
			LOGGER.log(Level.INFO, "End skip JSON object %s", skipField);
			return;
		}
		Concept obj = currentConcept();
		if (obj != null) {
			this.objectStack.pop();
			Property prop = currentProperty();
			if (prop != null && prop instanceof PropertyAtomConcept) {
				this.objectStack.pop();
			}
		}
	}
	
	private void startArray() throws IOException {
		if (skipField != null) {
			LOGGER.log(Level.INFO, "Start skip JSON array %s", skipField);
			parser.skipChildren();
		}
	}
	
	private void endArray() {
		if (skipField != null) {
			LOGGER.log(Level.INFO, "End skip JSON array %s", skipField);
			return;
		}
		Property prop = currentProperty();
		if (prop != null && prop instanceof PropertyArray) {
			this.objectStack.pop();
		}
	}
	
	private void startField(String fieldName) {
		Object obj = this.objectStack.peek();
		if (obj != null && obj instanceof String) {
			// cleanup previous field if necessary
			LOGGER.log(Level.WARN, "Got new field %s while processing old field %s", fieldName, obj);					
			this.objectStack.pop();
		}
		
		// skip field unless it is defined in current concept
		this.skipField = fieldName;
		Concept cons = currentConcept();
		if (cons != null) {
			Property prop = getConceptProperty(cons, fieldName);
			if (null != prop) {
				this.objectStack.push(fieldName);
				this.skipField = null;
			}
		}
	}
	
	private void setPropertyValue(String value) {
		if (skipField != null) {
			LOGGER.log(Level.INFO, "Skip proprety %s of value %s", skipField, value);
			return;
		}
		Property prop = currentProperty();
		if (this.objectStack.peek() instanceof String) {
			if (null == prop || !(prop instanceof PropertyArray)) {
				this.objectStack.pop();
			}
		}
		if (null == prop || null == value) {
			// not property or value to set in current concept
			LOGGER.log(Level.INFO, "Ingnore proprety value: %s", value);
			return;
		}
		if (prop instanceof Property.PropertyLong) {
			long v = 0;
			try {
				v = Long.parseLong(value);
			} catch (Exception e) {
				LOGGER.log(Level.WARN, "Cannot parse long value: [%s]", value);					
			}
			if (prop instanceof PropertyArrayLong) {
				PropertyArrayHelper.appendLong((PropertyArrayLong) prop, v, 0);
			} else {
				PropertyHelper.setLong((PropertyAtomLong) prop, v, 0);
			}
		} else if (prop instanceof Property.PropertyInt) {
			int v = 0;
			try {
				v = Integer.parseInt(value);
			} catch (Exception e) {
				LOGGER.log(Level.WARN, "Cannot parse int value: [%s]", value);					
			}
			if (prop instanceof PropertyArrayInt) {
				PropertyArrayHelper.appendInt((PropertyArrayInt) prop, v, 0);
			} else {
				PropertyHelper.setInt((PropertyAtomInt) prop, v, 0);
			}
		} else if (prop instanceof Property.PropertyDouble) {
			double v = 0;
			try {
				v = Double.parseDouble(value);
			} catch (Exception e) {
				LOGGER.log(Level.WARN, "Cannot parse double value: [%s]", value);					
			}
			if (prop instanceof PropertyArrayDouble) {
				PropertyArrayHelper.appendDouble((PropertyArrayDouble) prop, v, 0);
			} else {
				PropertyHelper.setDouble((PropertyAtomDouble) prop, v, 0);
			}
		} else if (prop instanceof Property.PropertyBoolean) {
			Boolean v = false;
			if (!value.isEmpty()) {
				v = value.matches("[tTyY].*");
			}
			if (prop instanceof PropertyArrayBoolean) {
				PropertyArrayHelper.appendBoolean((PropertyArrayBoolean) prop, v, 0);
			} else {
				PropertyHelper.setBoolean((PropertyAtomBoolean) prop, v, 0);
			}
		} else if (prop instanceof Property.PropertyString) {
			if (prop instanceof PropertyArrayString) {
				PropertyArrayHelper.appendString((PropertyArrayString) prop, value, 0);
			} else {
				PropertyHelper.setString((PropertyAtomString) prop, value, 0);
			}
		} else if (prop instanceof Property.PropertyDateTime) {
			try {
				Calendar v = Calendar.getInstance();
				String fmtStr = "yyyy-MM-dd'T'HH:mm:ssX";
				if (value.indexOf('.') > 0) {
					fmtStr = "yyyy-MM-dd'T'HH:mm:ss.SSSX";
				}
				SimpleDateFormat df = new SimpleDateFormat(fmtStr);
				v.setTime(df.parse(value));
				if (prop instanceof PropertyArrayDateTime) {
					PropertyArrayHelper.appendDateTime((PropertyArrayDateTime) prop, v, 0);
				} else {
					PropertyHelper.setDateTime((PropertyAtomDateTime) prop, v, 0);
				}
			} catch (Exception e) {
				LOGGER.log(Level.WARN, "Cannot parse datetime value: [%s]", value);					
			}
		}
	}

	private Concept createConcept(String uri) {
		try {
			TypeManager mgr = RuleSessionManager.getCurrentRuleSession().getRuleServiceProvider().getTypeManager();
			return (Concept) mgr.createEntity(uri);
		} catch (Exception e) {
			LOGGER.log(Level.WARN, "Exception creating concept of type %s: %s", uri, e.getMessage());
			e.printStackTrace();
			return null;
		}
	}
	
	private Concept currentConcept() {
		Object obj = this.objectStack.peek();
		if (obj instanceof Concept) {
			return (Concept) obj;
		}
		else {
			return null;
		}
	}
	
	private Property currentProperty() {
		if (this.objectStack.size() > 1) {
			Object obj = this.objectStack.peek();
			if (obj instanceof String) {
				Concept cons = (Concept) this.objectStack.get(this.objectStack.size() - 2);
				return getConceptProperty(cons, (String) obj);
			}
		}
		return null;
	}
	
	private Property getConceptProperty(Concept cons, String propertyName) {
		if (null == cons) {
			return null;
		}
		String prop = propertyName;
		if ("id".equals(prop)) {
			prop = "idField";
		}
		return cons.getProperty(prop);
	}

	private String getPropertyConceptType(Property prop) {
		if (prop instanceof Property.PropertyConcept) {
			Property.PropertyConcept pc = (Property.PropertyConcept) prop;
			String type = pc.getType().getName();
			if (type != null && type.startsWith("be.gen.")) {
				type = type.substring(6);
				return type.replace('.', '/');
			}
		}
		return null;
	}

}
